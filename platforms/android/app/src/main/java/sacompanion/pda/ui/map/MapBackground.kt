package sacompanion.pda.ui.map

/**
 * Where the map picture comes from.
 *
 * - [Placeholder]: generated in code (grid + labeled zones).
 * - [Asset]: a picture bundled inside the app (app/src/main/assets); no file to place on the device.
 * - [FileImage]: your own image file. It is stretched to cover the whole
 *   -3000..+3000 world square, so it should be a square top-down map with north up.
 *
 * Change the choice in AppGraph.mapBackground.
 */
sealed interface MapBackground {
    data object Placeholder : MapBackground
    data class FileImage(val path: String) : MapBackground
    /** A picture bundled inside the app (the app/src/main/assets folder). */
    data class Asset(val name: String) : MapBackground
}
