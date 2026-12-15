package id.fichy.camera.document.ml

enum class MlRejection {
    None,
    NoRgbFrame,
    BadOutput,
    MissingCorner,
    WeakCorner,
    NotConvex,
    TooSmall,
    InferenceFailed,
}
