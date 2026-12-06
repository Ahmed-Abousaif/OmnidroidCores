package com.omnidroid.tools.libretrodb

internal data class SliceSpec(
    val id: String,
    val systems: List<String>,
    val cores: List<String>,
)

internal object SliceLayout {
    const val SCHEMA_VERSION = 4

    val slices =
        listOf(
            SliceSpec("atari5200", listOf("atari5200"), listOf("a5200")),
            SliceSpec("atari800", listOf("atari800"), listOf("atari800")),
            SliceSpec("saturn", listOf("saturn"), listOf("yabasanshiro")),
            SliceSpec("cdi", listOf("cdi"), listOf("opencdi")),
            SliceSpec("3do", listOf("3do"), listOf("opera")),
            SliceSpec("colecovision", listOf("colecovision"), listOf("gearcoleco")),
            SliceSpec("c64", listOf("c64"), listOf("vice_x64")),
            SliceSpec("msx", listOf("msx"), listOf("fmsx")),
            SliceSpec("msx2", listOf("msx2"), listOf("fmsx")),
            SliceSpec("apple2", listOf("apple2"), listOf("applewin")),
            SliceSpec("jaguar", listOf("jaguar"), listOf("virtualjaguar")),
            SliceSpec("atari2600", listOf("atari2600"), listOf("stella")),
            SliceSpec("nes", listOf("nes"), listOf("fceumm")),
            SliceSpec("snes", listOf("snes"), listOf("snes9x")),
            SliceSpec("sg1000", listOf("sg1000"), listOf("gearsystem")),
            SliceSpec("sms", listOf("sms"), listOf("genesis_plus_gx", "gearsystem")),
            SliceSpec("md", listOf("md"), listOf("genesis_plus_gx", "picodrive")),
            SliceSpec("scd", listOf("scd"), listOf("genesis_plus_gx", "picodrive")),
            SliceSpec("32x", listOf("32x"), listOf("picodrive")),
            SliceSpec("gg", listOf("gg"), listOf("genesis_plus_gx", "gearsystem")),
            SliceSpec("gb", listOf("gb"), listOf("gambatte")),
            SliceSpec("gbc", listOf("gbc"), listOf("gambatte")),
            SliceSpec("gba", listOf("gba"), listOf("mgba")),
            SliceSpec("n64", listOf("n64"), listOf("mupen64plus_next_gles3")),
            SliceSpec("psx", listOf("psx"), listOf("pcsx_rearmed")),
            SliceSpec("psp", listOf("psp"), listOf("ppsspp")),
            SliceSpec("arcade", listOf("fbneo", "mame2003plus"), listOf("fbneo")),
            SliceSpec("nds", listOf("nds"), listOf("melondsds")),
            SliceSpec("3ds", listOf("3ds"), listOf("azahar")),
            SliceSpec("atari7800", listOf("atari7800"), listOf("prosystem")),
            SliceSpec("lynx", listOf("lynx"), listOf("handy")),
            SliceSpec("pce", listOf("pce"), listOf("mednafen_pce_fast", "geargrafx")),
            SliceSpec("pcecd", listOf("pcecd"), listOf("geargrafx", "mednafen_pce_fast")),
            SliceSpec("ngp", listOf("ngp"), listOf("mednafen_ngp")),
            SliceSpec("ngc", listOf("ngc"), listOf("mednafen_ngp")),
            SliceSpec("ws", listOf("ws"), listOf("mednafen_wswan")),
            SliceSpec("wsc", listOf("wsc"), listOf("mednafen_wswan")),
            SliceSpec("dos", listOf("dos"), listOf("dosbox_pure")),
            SliceSpec("ps2", listOf("ps2"), listOf("armsx2")),
            SliceSpec("gamecube", listOf("gamecube"), listOf("dolphin")),
            SliceSpec("wii", listOf("wii"), listOf("dolphin")),
            SliceSpec("wiiu", listOf("wiiu"), listOf("cemu")),
            SliceSpec("dreamcast", listOf("dreamcast"), listOf("flycast")),
            SliceSpec("switch", listOf("switch"), listOf("switch")),
        )

    fun coreDirectory(coreName: String): String = "omnidroid_core_$coreName"
}
