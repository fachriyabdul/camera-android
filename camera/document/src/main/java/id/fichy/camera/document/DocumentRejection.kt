package id.fichy.camera.document

enum class DocumentRejection {
    None,
    LowContrast,
    NoRegion,
    TouchesBorder,
    NotConvex,
    Skewed,
    TooSmall,
    LowFill,
    BadAspect,
}
