package com.boardbuddy.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight, self-contained 24dp vector icons to avoid pulling material-icons-extended.
 */
object BoardBuddyIcons {

    val Today: ImageVector by lazy {
        vectorIcon("Today") {
            strokePath {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(4f, 10f)
                horizontalLineTo(20f)
                moveTo(8f, 3f)
                verticalLineTo(7f)
                moveTo(16f, 3f)
                verticalLineTo(7f)
                moveTo(9f, 15f)
                lineTo(11f, 17f)
                lineTo(15.5f, 12.5f)
            }
        }
    }

    val Subjects: ImageVector by lazy {
        vectorIcon("Subjects") {
            strokePath {
                moveTo(4f, 5f)
                horizontalLineTo(11f)
                verticalLineTo(19f)
                horizontalLineTo(4f)
                close()
                moveTo(13f, 5f)
                horizontalLineTo(20f)
                verticalLineTo(19f)
                horizontalLineTo(13f)
                close()
                moveTo(6.5f, 9f)
                horizontalLineTo(8.5f)
                moveTo(15.5f, 9f)
                horizontalLineTo(17.5f)
            }
        }
    }

    val Schedule: ImageVector by lazy {
        vectorIcon("Schedule") {
            strokePath {
                moveTo(3f, 5f)
                horizontalLineTo(21f)
                verticalLineTo(19f)
                horizontalLineTo(3f)
                close()
                moveTo(3f, 9.5f)
                horizontalLineTo(21f)
                moveTo(9f, 9.5f)
                verticalLineTo(19f)
                moveTo(15f, 9.5f)
                verticalLineTo(19f)
            }
        }
    }

    val Deadlines: ImageVector by lazy {
        vectorIcon("Deadlines") {
            strokePath {
                moveTo(9f, 5f)
                horizontalLineTo(15f)
                moveTo(5f, 7f)
                horizontalLineTo(19f)
                verticalLineTo(20f)
                horizontalLineTo(5f)
                close()
                moveTo(9f, 12f)
                horizontalLineTo(16f)
                moveTo(9f, 16f)
                horizontalLineTo(14f)
            }
        }
    }

    val Notes: ImageVector by lazy {
        vectorIcon("Notes") {
            strokePath {
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                verticalLineTo(20f)
                horizontalLineTo(5f)
                close()
                moveTo(8f, 9f)
                horizontalLineTo(16f)
                moveTo(8f, 13f)
                horizontalLineTo(16f)
                moveTo(8f, 17f)
                horizontalLineTo(13f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        vectorIcon("Settings") {
            strokePath {
                moveTo(12f, 8.5f)
                arcTo(3.5f, 3.5f, 0f, true, true, 11.99f, 8.5f)
                moveTo(12f, 3f)
                verticalLineTo(5.2f)
                moveTo(12f, 18.8f)
                verticalLineTo(21f)
                moveTo(3f, 12f)
                horizontalLineTo(5.2f)
                moveTo(18.8f, 12f)
                horizontalLineTo(21f)
                moveTo(5.6f, 5.6f)
                lineTo(7.2f, 7.2f)
                moveTo(16.8f, 16.8f)
                lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f)
                lineTo(16.8f, 7.2f)
                moveTo(7.2f, 16.8f)
                lineTo(5.6f, 18.4f)
            }
        }
    }

    val Search: ImageVector by lazy {
        vectorIcon("Search") {
            strokePath {
                moveTo(10.5f, 4.5f)
                arcTo(6f, 6f, 0f, true, true, 10.49f, 4.5f)
                moveTo(15f, 15f)
                lineTo(20f, 20f)
            }
        }
    }

    val Add: ImageVector by lazy {
        vectorIcon("Add") {
            strokePath {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val Close: ImageVector by lazy {
        vectorIcon("Close") {
            strokePath {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        vectorIcon("Edit") {
            strokePath {
                moveTo(4f, 20f)
                lineTo(8.5f, 19f)
                lineTo(19f, 8.5f)
                lineTo(15.5f, 5f)
                lineTo(5f, 15.5f)
                close()
                moveTo(13.5f, 7f)
                lineTo(17f, 10.5f)
            }
        }
    }

    val Delete: ImageVector by lazy {
        vectorIcon("Delete") {
            strokePath {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                moveTo(9f, 7f)
                verticalLineTo(4.5f)
                horizontalLineTo(15f)
                verticalLineTo(7f)
                moveTo(6.5f, 7f)
                lineTo(7.5f, 20f)
                horizontalLineTo(16.5f)
                lineTo(17.5f, 7f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        vectorIcon("ArrowBack") {
            strokePath {
                moveTo(19f, 12f)
                horizontalLineTo(5f)
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        vectorIcon("ChevronRight") {
            strokePath {
                moveTo(9f, 6f)
                lineTo(15f, 12f)
                lineTo(9f, 18f)
            }
        }
    }

    val Person: ImageVector by lazy {
        vectorIcon("Person") {
            strokePath {
                moveTo(12f, 5f)
                arcTo(3.2f, 3.2f, 0f, true, true, 11.99f, 5f)
                moveTo(5f, 19.5f)
                curveTo(5f, 15.8f, 8f, 14f, 12f, 14f)
                curveTo(16f, 14f, 19f, 15.8f, 19f, 19.5f)
            }
        }
    }

    val Location: ImageVector by lazy {
        vectorIcon("Location") {
            strokePath {
                moveTo(12f, 21f)
                curveTo(12f, 21f, 18f, 14.5f, 18f, 9.8f)
                arcTo(6f, 6f, 0f, true, false, 6f, 9.8f)
                curveTo(6f, 14.5f, 12f, 21f, 12f, 21f)
                close()
                moveTo(12f, 7.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 11.99f, 7.5f)
            }
        }
    }

    val Check: ImageVector by lazy {
        vectorIcon("Check") {
            strokePath {
                moveTo(5f, 12.5f)
                lineTo(10f, 17.5f)
                lineTo(19f, 7f)
            }
        }
    }

    private fun vectorIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block
        )
    }
}
