package com.antigem.idmclone.ui.torrent

/**
 * Torrents are deliberately a separate engine. This build ships the UI/entry points but no native
 * BitTorrent library; wire in jlibtorrent or an equivalent to enable real transfers.
 */
object TorrentManager {
    fun add(target: String): String = when {
        target.startsWith("magnet:") || target.contains(".torrent", true) ->
            "Accepted: $target\nTorrent engine is not bundled in this build."
        target.isBlank() -> "Enter a magnet link or .torrent URL."
        else -> "Enter a magnet link, .torrent URL, or pick a local .torrent file."
    }
}
