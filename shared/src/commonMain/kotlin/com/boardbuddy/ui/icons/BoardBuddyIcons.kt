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

    val ChevronLeft: ImageVector by lazy {
        vectorIcon("ChevronLeft") {
            strokePath {
                moveTo(15f, 6f)
                lineTo(9f, 12f)
                lineTo(15f, 18f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        vectorIcon("Clock") {
            strokePath {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
                moveTo(12f, 7.5f)
                verticalLineTo(12f)
                lineTo(15.2f, 14f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        vectorIcon("Repeat") {
            strokePath {
                moveTo(17f, 3f)
                lineTo(20f, 6f)
                lineTo(17f, 9f)
                moveTo(4f, 11f)
                verticalLineTo(9f)
                arcTo(3f, 3f, 0f, false, true, 7f, 6f)
                horizontalLineTo(20f)
                moveTo(7f, 21f)
                lineTo(4f, 18f)
                lineTo(7f, 15f)
                moveTo(20f, 13f)
                verticalLineTo(15f)
                arcTo(3f, 3f, 0f, false, true, 17f, 18f)
                horizontalLineTo(4f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        vectorIcon("Warning") {
            strokePath {
                moveTo(12f, 3.5f)
                lineTo(21f, 19.5f)
                horizontalLineTo(3f)
                close()
                moveTo(12f, 9.5f)
                verticalLineTo(14f)
                moveTo(12f, 17f)
                verticalLineTo(17.3f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        vectorIcon("Undo") {
            strokePath {
                moveTo(9f, 7f)
                lineTo(4f, 11f)
                lineTo(9f, 15f)
                moveTo(4f, 11f)
                horizontalLineTo(15f)
                arcTo(4.5f, 4.5f, 0f, true, true, 15f, 20f)
                horizontalLineTo(12f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        vectorIcon("Bell") {
            strokePath {
                moveTo(6f, 16f)
                verticalLineTo(10f)
                arcTo(6f, 6f, 0f, false, true, 18f, 10f)
                verticalLineTo(16f)
                lineTo(20f, 18f)
                horizontalLineTo(4f)
                close()
                moveTo(10f, 20f)
                arcTo(2f, 2f, 0f, false, false, 14f, 20f)
            }
        }
    }

    val AttachFile: ImageVector by lazy {
        vectorIcon("AttachFile") {
            strokePath {
                moveTo(16.5f, 6.5f)
                verticalLineTo(16f)
                arcTo(4.5f, 4.5f, 0f, false, true, 7.5f, 16f)
                verticalLineTo(7.5f)
                arcTo(3f, 3f, 0f, false, true, 13.5f, 7.5f)
                verticalLineTo(15.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 10.5f, 15.5f)
                verticalLineTo(8.5f)
            }
        }
    }

    val Image: ImageVector by lazy {
        vectorIcon("Image") {
            strokePath {
                moveTo(4f, 5f)
                horizontalLineTo(20f)
                verticalLineTo(19f)
                horizontalLineTo(4f)
                close()
                moveTo(8.5f, 9.5f)
                arcTo(1.5f, 1.5f, 0f, true, true, 8.49f, 9.5f)
                moveTo(5f, 17f)
                lineTo(10f, 12.5f)
                lineTo(13.5f, 15.5f)
                lineTo(16.5f, 13f)
                lineTo(19f, 17f)
            }
        }
    }

    val FolderOpen: ImageVector by lazy {
        vectorIcon("FolderOpen") {
            strokePath {
                moveTo(3f, 7f)
                horizontalLineTo(9f)
                lineTo(11f, 9.5f)
                horizontalLineTo(21f)
                verticalLineTo(18.5f)
                horizontalLineTo(3f)
                close()
            }
        }
    }

    val OpenExternal: ImageVector by lazy {
        vectorIcon("OpenExternal") {
            strokePath {
                moveTo(14f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(10f)
                moveTo(10f, 14f)
                lineTo(20f, 4f)
                moveTo(18f, 14f)
                verticalLineTo(19.5f)
                horizontalLineTo(4.5f)
                verticalLineTo(6f)
                horizontalLineTo(10f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        vectorIcon("Eye") {
            strokePath {
                moveTo(2.5f, 12f)
                curveTo(5f, 7.5f, 8.5f, 6f, 12f, 6f)
                curveTo(15.5f, 6f, 19f, 7.5f, 21.5f, 12f)
                curveTo(19f, 16.5f, 15.5f, 18f, 12f, 18f)
                curveTo(8.5f, 18f, 5f, 16.5f, 2.5f, 12f)
                close()
                moveTo(12f, 9.5f)
                arcTo(2.5f, 2.5f, 0f, true, true, 11.99f, 9.5f)
            }
        }
    }

    val ZoomIn: ImageVector by lazy {
        vectorIcon("ZoomIn") {
            strokePath {
                moveTo(10.5f, 4.5f)
                arcTo(6f, 6f, 0f, true, true, 10.49f, 4.5f)
                moveTo(15f, 15f)
                lineTo(20f, 20f)
                moveTo(10.5f, 8f)
                verticalLineTo(13f)
                moveTo(8f, 10.5f)
                horizontalLineTo(13f)
            }
        }
    }

    val ZoomOut: ImageVector by lazy {
        vectorIcon("ZoomOut") {
            strokePath {
                moveTo(10.5f, 4.5f)
                arcTo(6f, 6f, 0f, true, true, 10.49f, 4.5f)
                moveTo(15f, 15f)
                lineTo(20f, 20f)
                moveTo(8f, 10.5f)
                horizontalLineTo(13f)
            }
        }
    }

    val Whiteboard: ImageVector by lazy {
        vectorIcon("Whiteboard") {
            strokePath {
                moveTo(3.5f, 4.5f)
                horizontalLineTo(20.5f)
                verticalLineTo(15.5f)
                horizontalLineTo(3.5f)
                close()
                moveTo(8f, 20f)
                lineTo(10.5f, 15.5f)
                moveTo(16f, 20f)
                lineTo(13.5f, 15.5f)
                moveTo(7.5f, 11.5f)
                curveTo(9.5f, 8.2f, 11.5f, 12.2f, 14f, 9f)
                lineTo(16.5f, 10.5f)
            }
        }
    }

    val Pen: ImageVector by lazy {
        vectorIcon("Pen") {
            strokePath {
                moveTo(3.5f, 20.5f)
                lineTo(5f, 15.5f)
                lineTo(16.2f, 4.3f)
                arcTo(1.8f, 1.8f, 0f, false, true, 18.7f, 4.3f)
                lineTo(19.7f, 5.3f)
                arcTo(1.8f, 1.8f, 0f, false, true, 19.7f, 7.8f)
                lineTo(8.5f, 19f)
                close()
                moveTo(14f, 6.5f)
                lineTo(17.5f, 10f)
            }
        }
    }

    val Eraser: ImageVector by lazy {
        vectorIcon("Eraser") {
            strokePath {
                moveTo(14.5f, 4.5f)
                lineTo(20f, 10f)
                lineTo(10.5f, 19.5f)
                horizontalLineTo(5.5f)
                lineTo(3.5f, 17.5f)
                lineTo(14.5f, 4.5f)
                close()
                moveTo(10f, 19.5f)
                horizontalLineTo(20.5f)
                moveTo(8.5f, 11.5f)
                lineTo(14f, 17f)
            }
        }
    }

    val Redo: ImageVector by lazy {
        vectorIcon("Redo") {
            strokePath {
                moveTo(15f, 7f)
                lineTo(20f, 11f)
                lineTo(15f, 15f)
                moveTo(20f, 11f)
                horizontalLineTo(9f)
                arcTo(4.5f, 4.5f, 0f, true, false, 9f, 20f)
                horizontalLineTo(12f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        vectorIcon("Palette") {
            strokePath {
                moveTo(12f, 20.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 20.5f, 12f)
                curveTo(20.5f, 14f, 19f, 15f, 17.3f, 15f)
                horizontalLineTo(15.2f)
                arcTo(1.8f, 1.8f, 0f, false, false, 13.7f, 17.8f)
                curveTo(14.3f, 18.8f, 13.7f, 20.5f, 12f, 20.5f)
                close()
                moveTo(7.5f, 10.5f)
                horizontalLineTo(7.6f)
                moveTo(10.5f, 7.5f)
                horizontalLineTo(10.6f)
                moveTo(14.5f, 8f)
                horizontalLineTo(14.6f)
                moveTo(16.5f, 11f)
                horizontalLineTo(16.6f)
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
