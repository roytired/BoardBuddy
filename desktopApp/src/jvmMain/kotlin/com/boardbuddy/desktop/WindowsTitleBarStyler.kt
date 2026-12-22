package com.boardbuddy.desktop

import androidx.compose.ui.awt.ComposeWindow
import java.lang.reflect.Array as JavaArray
import java.lang.reflect.Method
import java.lang.invoke.MethodHandle
import java.util.Optional

/**
 * Applies Windows native dark mode and caption colors to a [ComposeWindow]'s non-client title bar
 * using JDK 22+'s built-in Foreign Function & Memory (FFM) API invoked reflectively so
 * `:desktopApp` stays `JvmTarget.JVM_17`-compatible with zero third-party JNI/DLL dependencies.
 */
internal object WindowsTitleBarStyler {

    private const val DWMWA_USE_IMMERSIVE_DARK_MODE_BEFORE_20H1 = 19
    private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
    private const val DWMWA_CAPTION_COLOR = 35
    private const val DWMWA_COLOR_DEFAULT = -1 // 0xFFFFFFFF

    // SWP_NOSIZE | SWP_NOMOVE | SWP_NOZORDER | SWP_NOACTIVATE | SWP_FRAMECHANGED
    private const val SWP_REFRESH_FRAME_FLAGS = 0x0001 or 0x0002 or 0x0004 or 0x0010 or 0x0020

    private val bridge: FfmBridge? by lazy { createFfmBridge() }

    /**
     * Converts a Compose/Java ARGB color (`0xAARRGGBB`) to a Win32 `COLORREF` (`0x00BBGGRR`).
     */
    internal fun argbToWin32ColorRef(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return (b shl 16) or (g shl 8) or r
    }

    fun isSupported(): Boolean = bridge != null

    fun applyToHwnd(hwnd: Long, isDark: Boolean, darkCaptionColorArgb: Int): Boolean {
        if (hwnd == 0L) return false
        val activeBridge = bridge ?: return false
        val hwndSegment = activeBridge.ofAddress(hwnd) ?: return false

        val darkModeValue = if (isDark) 1 else 0
        var darkModeHr = activeBridge.setDwmIntAttribute(
            hwndSegment = hwndSegment,
            attribute = DWMWA_USE_IMMERSIVE_DARK_MODE,
            value = darkModeValue
        )
        if (darkModeHr < 0) {
            darkModeHr = activeBridge.setDwmIntAttribute(
                hwndSegment = hwndSegment,
                attribute = DWMWA_USE_IMMERSIVE_DARK_MODE_BEFORE_20H1,
                value = darkModeValue
            )
        }

        // DWMWA_CAPTION_COLOR is Windows 11 (build 22000+); safely ignored if unsupported on Windows 10.
        val captionColorRef = if (isDark) {
            argbToWin32ColorRef(darkCaptionColorArgb)
        } else {
            DWMWA_COLOR_DEFAULT
        }
        activeBridge.setDwmIntAttribute(
            hwndSegment = hwndSegment,
            attribute = DWMWA_CAPTION_COLOR,
            value = captionColorRef
        )

        activeBridge.refreshFrame(hwndSegment)
        return darkModeHr >= 0
    }

    fun apply(window: ComposeWindow, isDark: Boolean, darkCaptionColorArgb: Int): Boolean {
        val hwnd = runCatching { window.windowHandle }.getOrDefault(0L)
        return applyToHwnd(hwnd, isDark, darkCaptionColorArgb)
    }

    private class FfmBridge(
        private val ofAddressMethod: Method,
        private val ofConfinedArenaMethod: Method,
        private val closeArenaMethod: Method,
        private val allocateFromIntMethod: Method,
        private val javaIntLayout: Any,
        private val memorySegmentNull: Any,
        private val dwmSetWindowAttribute: MethodHandle,
        private val setWindowPos: MethodHandle?
    ) {
        fun ofAddress(hwnd: Long): Any? = runCatching {
            ofAddressMethod.invoke(null, hwnd)
        }.getOrNull()

        fun setDwmIntAttribute(hwndSegment: Any, attribute: Int, value: Int): Int {
            val arena = runCatching { ofConfinedArenaMethod.invoke(null) }.getOrNull() ?: return -1
            return try {
                val valueSegment = allocateFromIntMethod.invoke(arena, javaIntLayout, value)
                (dwmSetWindowAttribute.invokeWithArguments(hwndSegment, attribute, valueSegment, 4) as? Int) ?: -1
            } catch (_: Throwable) {
                -1
            } finally {
                runCatching { closeArenaMethod.invoke(arena) }
            }
        }

        fun refreshFrame(hwndSegment: Any) {
            val handle = setWindowPos ?: return
            runCatching {
                handle.invokeWithArguments(
                    hwndSegment,
                    memorySegmentNull,
                    0,
                    0,
                    0,
                    0,
                    SWP_REFRESH_FRAME_FLAGS
                )
            }
        }
    }

    private fun createFfmBridge(): FfmBridge? {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        if (!osName.contains("win")) return null

        return runCatching {
            val linkerClass = Class.forName("java.lang.foreign.Linker")
            val linkerOptionClass = Class.forName("java.lang.foreign.Linker\$Option")
            val symbolLookupClass = Class.forName("java.lang.foreign.SymbolLookup")
            val arenaClass = Class.forName("java.lang.foreign.Arena")
            val segmentAllocatorClass = Class.forName("java.lang.foreign.SegmentAllocator")
            val functionDescriptorClass = Class.forName("java.lang.foreign.FunctionDescriptor")
            val memoryLayoutClass = Class.forName("java.lang.foreign.MemoryLayout")
            val valueLayoutClass = Class.forName("java.lang.foreign.ValueLayout")
            val valueLayoutOfIntClass = Class.forName("java.lang.foreign.ValueLayout\$OfInt")
            val memorySegmentClass = Class.forName("java.lang.foreign.MemorySegment")

            val linker = linkerClass.getMethod("nativeLinker").invoke(null)
            val globalArena = arenaClass.getMethod("global").invoke(null)
            val ofConfinedArenaMethod = arenaClass.getMethod("ofConfined")
            val closeArenaMethod = arenaClass.getMethod("close")

            val javaIntLayout = valueLayoutClass.getField("JAVA_INT").get(null)
            val addressLayout = valueLayoutClass.getField("ADDRESS").get(null)
            val memorySegmentNull = memorySegmentClass.getField("NULL").get(null)

            val ofAddressMethod = memorySegmentClass.getMethod("ofAddress", Long::class.javaPrimitiveType)
            val allocateFromIntMethod = segmentAllocatorClass.getMethod(
                "allocateFrom",
                valueLayoutOfIntClass,
                Int::class.javaPrimitiveType
            )

            val libraryLookupMethod = symbolLookupClass.getMethod("libraryLookup", String::class.java, arenaClass)
            val findMethod = symbolLookupClass.getMethod("find", String::class.java)

            val memoryLayoutArrayClass = JavaArray.newInstance(memoryLayoutClass, 0).javaClass
            val linkerOptionArrayClass = JavaArray.newInstance(linkerOptionClass, 0).javaClass
            val emptyLinkerOptions = JavaArray.newInstance(linkerOptionClass, 0)

            val descriptorOfMethod = functionDescriptorClass.getMethod(
                "of",
                memoryLayoutClass,
                memoryLayoutArrayClass
            )
            val downcallHandleMethod = linkerClass.getMethod(
                "downcallHandle",
                memorySegmentClass,
                functionDescriptorClass,
                linkerOptionArrayClass
            )

            fun buildDescriptor(returnLayout: Any, vararg argLayouts: Any): Any {
                val argsArray = JavaArray.newInstance(memoryLayoutClass, argLayouts.size)
                argLayouts.forEachIndexed { index, layout ->
                    JavaArray.set(argsArray, index, layout)
                }
                return descriptorOfMethod.invoke(null, returnLayout, argsArray)
            }

            fun resolveDowncall(libraryName: String, symbolName: String, descriptor: Any): MethodHandle? {
                val lookup = runCatching { libraryLookupMethod.invoke(null, libraryName, globalArena) }.getOrNull()
                    ?: return null
                @Suppress("UNCHECKED_CAST")
                val optionalSymbol = findMethod.invoke(lookup, symbolName) as? Optional<Any> ?: return null
                if (!optionalSymbol.isPresent) return null
                val symbol = optionalSymbol.get()
                return downcallHandleMethod.invoke(linker, symbol, descriptor, emptyLinkerOptions) as? MethodHandle
            }

            val dwmDescriptor = buildDescriptor(
                javaIntLayout,
                addressLayout,
                javaIntLayout,
                addressLayout,
                javaIntLayout
            )
            val dwmSetWindowAttribute = resolveDowncall("dwmapi.dll", "DwmSetWindowAttribute", dwmDescriptor)
                ?: return@runCatching null

            val swpDescriptor = buildDescriptor(
                javaIntLayout,
                addressLayout,
                addressLayout,
                javaIntLayout,
                javaIntLayout,
                javaIntLayout,
                javaIntLayout,
                javaIntLayout
            )
            val setWindowPos = resolveDowncall("user32.dll", "SetWindowPos", swpDescriptor)

            FfmBridge(
                ofAddressMethod = ofAddressMethod,
                ofConfinedArenaMethod = ofConfinedArenaMethod,
                closeArenaMethod = closeArenaMethod,
                allocateFromIntMethod = allocateFromIntMethod,
                javaIntLayout = javaIntLayout,
                memorySegmentNull = memorySegmentNull,
                dwmSetWindowAttribute = dwmSetWindowAttribute,
                setWindowPos = setWindowPos
            )
        }.getOrNull()
    }
}
