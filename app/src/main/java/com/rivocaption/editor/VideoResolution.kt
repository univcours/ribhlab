package com.rivocaption.editor

/** Output video is never cropped to fill a preset. 1080p refers to the short side. */
enum class VideoResolution(val label: String, val shortSidePx: Int?) {
    ORIGINAL("Original", null),
    HD_720("720p", 720),
    FULL_HD_1080("1080p", 1080)
}
