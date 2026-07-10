package dev.anilbeesetti.nextplayer.feature.iptv

import dev.anilbeesetti.nextplayer.core.model.IptvChannel
import dev.anilbeesetti.nextplayer.core.model.IptvQuality

/**
 * A single row in the channel list. It represents one logical channel which may be available in
 * several quality [variants] (e.g. "BBC One SD/HD/FHD"). When there is only one variant the picker
 * is hidden and tapping plays it directly.
 */
data class ChannelListItem(
    val displayName: String,
    val groupTitle: String?,
    val logoUrl: String?,
    val isLive: Boolean,
    val variants: List<QualityOption>,
) {
    val hasMultipleQualities: Boolean get() = variants.size > 1

    /** Highest available quality — the default when the user taps the row. */
    val defaultVariant: QualityOption get() = variants.first()
}

data class QualityOption(
    val quality: IptvQuality,
    val channel: IptvChannel,
)

/**
 * Collapses a flat channel list into [ChannelListItem]s, merging quality variants that share the
 * same base name (within the same group). Variants are ordered highest-quality first.
 *
 * Potentially heavy for very large playlists (tens of thousands of channels), so callers should
 * invoke this off the main thread. [IptvQuality.fromName] is computed exactly once per channel and
 * the resulting base name is reused as the group's display name — no second pass.
 */
fun List<IptvChannel>.toChannelListItems(): List<ChannelListItem> {
    data class Key(val group: String?, val base: String)

    val grouped = LinkedHashMap<Key, MutableList<QualityOption>>()
    val baseNames = LinkedHashMap<Key, String>()
    for (channel in this) {
        val (quality, baseName) = IptvQuality.fromName(channel.name)
        val key = Key(channel.groupTitle, baseName.lowercase())
        grouped.getOrPut(key) { mutableListOf() }.add(QualityOption(quality, channel))
        baseNames.getOrPut(key) { baseName }
    }

    return grouped.entries.map { (key, options) ->
        val sorted = options.sortedByDescending { it.quality.ordinal }
        val representative = sorted.first().channel
        val baseName = baseNames.getValue(key)
        ChannelListItem(
            displayName = baseName.ifBlank { representative.name },
            groupTitle = representative.groupTitle,
            logoUrl = sorted.firstNotNullOfOrNull { it.channel.logoUrl },
            isLive = sorted.any { it.channel.isLive },
            variants = sorted,
        )
    }
}
