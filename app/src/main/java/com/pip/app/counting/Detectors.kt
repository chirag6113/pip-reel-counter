package com.pip.app.counting

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import java.util.ArrayDeque

/** A flattened, lightweight copy of one on-screen node. */
data class Node(val id: String, val text: String, val desc: String, val cls: String, val r: Rect, val visible: Boolean)

/** Result of looking at one screen of a reel app. */
data class Scan(val isReel: Boolean, val signature: String?, val how: String)

object ReelApps {
    const val INSTAGRAM = "com.instagram.android"
    const val INSTAGRAM_LITE = "com.instagram.lite"
    const val YOUTUBE = "com.google.android.youtube"
    const val TIKTOK = "com.zhiliaoapp.musically"
    const val TIKTOK_ASIA = "com.ss.android.ugc.trill"
    const val FACEBOOK = "com.facebook.katana"
    const val SNAPCHAT = "com.snapchat.android"
    const val MOJ = "in.mohalla.video"
    const val JOSH = "com.eterno.shortvideos"

    val labels = linkedMapOf(
        INSTAGRAM to "Instagram Reels", INSTAGRAM_LITE to "Instagram Reels", YOUTUBE to "YouTube Shorts",
        TIKTOK to "TikTok", TIKTOK_ASIA to "TikTok", FACEBOOK to "Facebook Reels", SNAPCHAT to "Snapchat Spotlight",
        MOJ to "Moj", JOSH to "Josh",
    )
}

/**
 * Detects "a short video is on screen" and gives each short a signature so we count
 * +1 only when the user moves to a NEW short.
 *
 * Strategy (same idea the reference apps use):
 *  1. Known view-ids per app (fast, precise).
 *  2. Generic layout fingerprint fallback: a vertical rail of like/comment/share actions on the
 *     right edge + a full-screen container. Works when apps rename their ids.
 */
object Detectors {
    private const val MAX_NODES = 900

    private val IG_REEL = setOf("clips_viewer_view_pager", "clips_viewer_container", "clips_viewer_video_layout")
    private val YT_REEL = setOf("reel_recycler", "reel_player_page_container", "reel_watch_player")
    private val railWords = Regex("(?i)\\b(like|likes|comment|comments|share|send|remix|save|reply)\\b")

    fun flatten(root: AccessibilityNodeInfo): List<Node> {
        val out = ArrayList<Node>(256)
        val q = ArrayDeque<AccessibilityNodeInfo>()
        q.add(root)
        while (q.isNotEmpty() && out.size < MAX_NODES) {
            val n = q.poll() ?: break
            val r = Rect(); n.getBoundsInScreen(r)
            val id = n.viewIdResourceName?.substringAfter(":id/") ?: ""
            out.add(Node(id, n.text?.toString()?.trim() ?: "", n.contentDescription?.toString()?.trim() ?: "", n.className?.toString() ?: "", r, n.isVisibleToUser))
            for (i in 0 until n.childCount) n.getChild(i)?.let { q.add(it) }
        }
        return out
    }

    private fun Node.big(screen: Rect) = visible && r.width() > screen.width() * 0.6f && r.height() > screen.height() * 0.5f

    fun scan(pkg: String, nodes: List<Node>, screen: Rect): Scan = when (pkg) {
        ReelApps.INSTAGRAM, ReelApps.INSTAGRAM_LITE -> instagram(nodes, screen)
        ReelApps.YOUTUBE -> youtube(nodes, screen)
        else -> generic(nodes, screen)
    }

    private fun instagram(nodes: List<Node>, screen: Rect): Scan {
        val stories = nodes.any { it.id == "reel_viewer_root" && it.big(screen) } // stories, not reels
        val reel = !stories && nodes.any { it.id in IG_REEL && it.big(screen) }
        if (!reel) return generic(nodes, screen).let { if (stories) Scan(false, null, "ig-stories") else it }
        val author = nodes.filter { it.id == "clips_author_username" && it.visible && screen.contains(it.r) }.joinToString("|") { it.text }
        val caption = nodes.firstOrNull { it.visible && it.id.contains("caption") && it.text.length > 3 }?.text?.take(60) ?: ""
        val sig = (author + "#" + caption).takeIf { it.length > 2 } ?: generic(nodes, screen).signature
        return Scan(true, sig, "ig-ids")
    }

    private fun youtube(nodes: List<Node>, screen: Rect): Scan {
        val reel = nodes.any { it.id in YT_REEL && it.big(screen) }
        if (!reel) return Scan(false, null, "yt-none")
        val channel = nodes.firstOrNull { it.visible && it.desc.startsWith("Go to channel") }?.desc ?: ""
        val footerTop = screen.top + screen.height() * 0.6f
        val caption = nodes.firstOrNull { it.visible && it.r.top > footerTop && it.r.right < screen.width() * 0.86f && (it.desc.length > 12 || it.text.length > 12) && !it.desc.startsWith("Go to channel") && !it.desc.startsWith("Subscribe") }
            ?.let { (it.desc.ifEmpty { it.text }).take(60) } ?: ""
        val length = nodes.firstOrNull { it.cls.endsWith("SeekBar") }?.desc?.substringAfter(" of ", "") ?: ""
        val sig = "$channel#$caption#$length"
        return Scan(true, sig.takeIf { it.length > 3 }, "yt-ids")
    }

    /** Fallback fingerprint for any short-video app. */
    fun generic(nodes: List<Node>, screen: Rect): Scan {
        val w = screen.width(); val h = screen.height()
        val rail = nodes.filter { n ->
            n.visible && n.r.centerX() > w * 0.74f && n.r.centerY() > h * 0.3f &&
                (railWords.containsMatchIn(n.desc) || railWords.containsMatchIn(n.text))
        }.distinctBy { it.r.centerY() / 20 }
        val full = nodes.any { it.big(screen) && (it.cls.contains("ViewPager") || it.cls.contains("RecyclerView")) }
        if (rail.size < 3 || !full) return Scan(false, null, "generic-none")
        val handle = nodes.firstOrNull { n -> n.visible && n.r.centerX() < w * 0.75f && n.r.centerY() > h * 0.55f && (n.text.startsWith("@") || n.desc.contains("@")) }
            ?.let { it.text.ifEmpty { it.desc } } ?: ""
        val caption = nodes.firstOrNull { n -> n.visible && n.r.centerX() < w * 0.75f && n.r.centerY() > h * 0.6f && n.text.length > 15 }?.text?.take(60) ?: ""
        // like-count text on the rail changes per video too — good extra entropy
        val railText = rail.joinToString(",") { it.desc.ifEmpty { it.text }.take(24) }
        return Scan(true, "$handle#$caption#$railText".takeIf { it.length > 3 }, "generic")
    }
}
