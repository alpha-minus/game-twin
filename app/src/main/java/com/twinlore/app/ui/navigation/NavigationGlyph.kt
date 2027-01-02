package com.twinlore.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.twinlore.app.ui.LocalPixelIcons

// Both bars share the same glyphs. Keep Material Icon's tint, label and touch target.
@Composable
internal fun navigationGlyph(icon: ImageVector): ImageVector =
    if (LocalPixelIcons.current) pixelGlyphs[icon] ?: icon else icon

internal val pixelGlyphs by lazy {
    mapOf(
        Icons.Default.ArrowBack to glyph("Library",
            "....#....",
            "...##....",
            "..##.....",
            ".##......",
            "#########",
            ".##......",
            "..##.....",
            "...##....",
            "....#...."),
        Icons.Default.MenuBook to glyph("Guide",
            ".........",
            "####.####",
            "#...#...#",
            "#.#.#.#.#",
            "#...#...#",
            "#.#.#.#.#",
            "#...#...#",
            "####.####",
            "....#...."),
        Icons.Default.Map to glyph("Map",
            "..##...##",
            "##.#.##.#",
            "#..##...#",
            "#..#..#.#",
            "#..#..#.#",
            "#..#..#.#",
            "#.##..###",
            "##..##...",
            "........."),
        Icons.Default.Image to glyph("Image",
            "#########",
            "#.......#",
            "#.##....#",
            "#.##..#.#",
            "#....####",
            "#..#.####",
            "#.#######",
            "#########",
            "........."),
        Icons.Default.EmojiEvents to glyph("Achievements",
            "..#####..",
            "#########",
            "#.#####.#",
            ".#######.",
            "...###...",
            "....#....",
            "....#....",
            "...###...",
            "..#####.."),
        Icons.Default.Checklist to glyph("Checklist",
            "..#......",
            "#.#.#####",
            ".#.......",
            "..#......",
            "#.#.#####",
            ".#.......",
            "..#......",
            "#.#.#####",
            ".#......."),
        Icons.Default.Edit to glyph("Notes",
            ".######..",
            ".#....##.",
            ".#.##..#.",
            ".#.....#.",
            ".#.###.#.",
            ".#.....#.",
            ".#.###.#.",
            ".#.....#.",
            ".#######."),
        Icons.Default.Language to glyph("Browser",
            "..#####..",
            ".#.#.#.#.",
            "#.#...#.#",
            "#.#...#.#",
            "#########",
            "#.#...#.#",
            "#.#...#.#",
            ".#.#.#.#.",
            "..#####.."),
        Icons.Default.AutoAwesome to glyph("AI",
            ".......#.",
            "...#..###",
            "...#...#.",
            "..###....",
            "#######..",
            "..###....",
            "...#...#.",
            "...#..###",
            ".......#."),
        Icons.Default.Bedtime to glyph("Sleep",
            "...###...",
            "..###....",
            ".###...#.",
            "###...###",
            "###....#.",
            "####.....",
            ".#####..#",
            "..######.",
            "...####.."),
        Icons.Default.MoreHoriz to glyph("Tools",
            ".........",
            ".........",
            ".........",
            ".........",
            "##..##.##",
            "##..##.##",
            ".........",
            ".........",
            "........."),
        Icons.Default.Settings to glyph("Settings",
            "...###...",
            ".#######.",
            ".##...##.",
            "##.....##",
            "##..#..##",
            "##.....##",
            ".##...##.",
            ".#######.",
            "...###..."),
        Icons.Default.SwapVert to glyph("Swap",
            "..#......",
            ".###.....",
            "#####.#..",
            "..#...#..",
            "..#...#..",
            "..#...#..",
            "..#.#####",
            ".....###.",
            "......#.."),
        Icons.Default.PictureInPictureAlt to glyph("Overlay",
            ".........",
            "#########",
            "#.......#",
            "#.......#",
            "#...###.#",
            "#...###.#",
            "#.......#",
            "#########",
            "........."),
        Icons.Filled.PushPin to glyph("Pin",
            "..#####..",
            "...###...",
            "...###...",
            "..#####..",
            ".#######.",
            "....#....",
            "....#....",
            "....#....",
            "....#...."),
        Icons.Outlined.PushPin to glyph("Unpin",
            "..#####..",
            "...#.#...",
            "...#.#...",
            "..#...#..",
            ".#######.",
            "....#....",
            "....#....",
            "....#....",
            "....#...."),
    )
}

private fun glyph(name: String, vararg rows: String): ImageVector =
    ImageVector.Builder("Pixel$name", 18.dp, 18.dp, 9f, 9f).apply {
        path(fill = SolidColor(Color.Black)) {
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, cell ->
                    if (cell == '#') {
                        moveTo(x.toFloat(), y.toFloat())
                        horizontalLineToRelative(1f)
                        verticalLineToRelative(1f)
                        horizontalLineToRelative(-1f)
                        close()
                    }
                }
            }
        }
    }.build()
