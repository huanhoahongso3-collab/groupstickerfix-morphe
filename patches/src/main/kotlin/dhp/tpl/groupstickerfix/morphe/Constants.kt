package dhp.tpl.groupstickerfix.morphe

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    const val MODULE_PACKAGE = "dhp.tpl.groupstickerfix"
    const val LOADER_CLASS = "Ldhp/tpl/groupstickerfix/morphe/GroupStickerFixLoader;"

    val COMPATIBILITY_FACEBOOK = Compatibility(
        name = "Facebook",
        packageName = "com.facebook.katana",
        apkFileType = ApkFileType.APK,
        appIconColor = 0x1877F2,
        targets = listOf(
            AppTarget(
                version = null,
                description = "Any version (GroupStickerFix resolves hooks dynamically via DexKit at runtime)"
            )
        )
    )

    val COMPATIBILITY_MESSENGER = Compatibility(
        name = "Messenger",
        packageName = "com.facebook.orca",
        apkFileType = ApkFileType.APK,
        appIconColor = 0x0084FF,
        targets = listOf(
            AppTarget(
                version = null,
                description = "Any version (GroupStickerFix resolves hooks dynamically via DexKit at runtime)"
            )
        )
    )

    val COMPATIBILITY_INSTAGRAM = Compatibility(
        name = "Instagram",
        packageName = "com.instagram.android",
        apkFileType = ApkFileType.APK,
        appIconColor = 0xE1306C,
        targets = listOf(
            AppTarget(
                version = null,
                description = "Any version (GroupStickerFix resolves hooks dynamically via DexKit at runtime)"
            )
        )
    )

    val COMPATIBILITY_SPOTIFY = Compatibility(
        name = "Spotify",
        packageName = "com.spotify.music",
        apkFileType = ApkFileType.APK,
        appIconColor = 0x1DB954,
        targets = listOf(
            AppTarget(
                version = "9.2.14.22",
                description = "Spotify 9.2.14.22 (direct Java bytecode patches, no Pine)"
            )
        )
    )

    val COMPATIBILITY_ZALO = Compatibility(
        name = "Zalo",
        packageName = "com.zing.zalo",
        apkFileType = ApkFileType.APK,
        appIconColor = 0x0068FF,
        targets = listOf(
            AppTarget(
                version = null,
                description = "Any version (GroupStickerFix resolves hooks dynamically via DexKit at runtime)"
            )
        )
    )
}
