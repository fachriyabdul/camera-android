package id.fichy.camera.core.api.analysis

class SharpnessMap(
    val columns: Int,
    val rows: Int,
    val values: FloatArray,
) {
    init {
        require(columns > 0 && rows > 0) { "grid must be positive" }
        require(values.size == columns * rows) { "values size must equal columns * rows" }
    }

    fun at(column: Int, row: Int): Float? = values[row * columns + column].takeUnless { it.isNaN() }

    companion object {
        const val DEFAULT_COLUMNS = 12
        const val DEFAULT_ROWS = 16
        private const val MIN_LUMA_VARIANCE = 100.0
        private const val MIN_EDGE = 3

        fun of(
            luma: ByteArray,
            width: Int,
            height: Int,
            columns: Int = DEFAULT_COLUMNS,
            rows: Int = DEFAULT_ROWS,
        ): SharpnessMap {
            require(width >= MIN_EDGE && height >= MIN_EDGE) { "image must be at least 3x3" }
            require(luma.size == width * height) { "luma size must equal width * height" }
            require(columns in 1..width && rows in 1..height) { "grid must fit the image" }
            val values = FloatArray(columns * rows)
            for (row in 0 until rows) {
                val top = maxOf(1, row * height / rows)
                val bottom = minOf(height - 1, (row + 1) * height / rows)
                for (column in 0 until columns) {
                    val left = maxOf(1, column * width / columns)
                    val right = minOf(width - 1, (column + 1) * width / columns)
                    values[row * columns + column] = tileScore(luma, width, left, right, top, bottom)
                }
            }
            return SharpnessMap(columns, rows, values)
        }

        private fun tileScore(luma: ByteArray, width: Int, left: Int, right: Int, top: Int, bottom: Int): Float {
            var sumLuma = 0L
            var sumLumaSquares = 0L
            var sumLaplacian = 0L
            var sumLaplacianSquares = 0L
            for (y in top until bottom) {
                for (x in left until right) {
                    val index = y * width + x
                    val centre = luma[index].toInt() and 0xFF
                    val around = (luma[index - 1].toInt() and 0xFF) + (luma[index + 1].toInt() and 0xFF) +
                        (luma[index - width].toInt() and 0xFF) + (luma[index + width].toInt() and 0xFF)
                    val laplacian = 4 * centre - around
                    sumLuma += centre
                    sumLumaSquares += centre.toLong() * centre
                    sumLaplacian += laplacian
                    sumLaplacianSquares += laplacian.toLong() * laplacian
                }
            }
            val count = (right - left) * (bottom - top)
            if (count <= 0) return Float.NaN
            val meanLuma = sumLuma.toDouble() / count
            val lumaVariance = sumLumaSquares.toDouble() / count - meanLuma * meanLuma
            if (lumaVariance < MIN_LUMA_VARIANCE) return Float.NaN
            val meanLaplacian = sumLaplacian.toDouble() / count
            val laplacianVariance = sumLaplacianSquares.toDouble() / count - meanLaplacian * meanLaplacian
            return (laplacianVariance / lumaVariance).toFloat()
        }
    }
}

internal fun SharpnessMap.rotated(degrees: Int): SharpnessMap {
    val turn = ((degrees % 360) + 360) % 360
    if (turn != 90 && turn != 180 && turn != 270) return this
    val outColumns = if (turn == 180) columns else rows
    val outRows = if (turn == 180) rows else columns
    val result = FloatArray(values.size)
    for (row in 0 until rows) {
        for (column in 0 until columns) {
            val newRow = when (turn) {
                90 -> column
                180 -> rows - 1 - row
                else -> columns - 1 - column
            }
            val newColumn = when (turn) {
                90 -> rows - 1 - row
                180 -> columns - 1 - column
                else -> row
            }
            result[newRow * outColumns + newColumn] = values[row * columns + column]
        }
    }
    return SharpnessMap(outColumns, outRows, result)
}

internal fun uprightSharpness(luma: ByteArray, width: Int, height: Int, rotationDegrees: Int): SharpnessMap {
    val turn = ((rotationDegrees % 360) + 360) % 360
    val swapped = turn == 90 || turn == 270
    val columns = if (swapped) SharpnessMap.DEFAULT_ROWS else SharpnessMap.DEFAULT_COLUMNS
    val rows = if (swapped) SharpnessMap.DEFAULT_COLUMNS else SharpnessMap.DEFAULT_ROWS
    return SharpnessMap.of(luma, width, height, columns, rows).rotated(turn)
}
