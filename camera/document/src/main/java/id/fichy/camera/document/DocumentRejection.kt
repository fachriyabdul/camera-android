package id.fichy.camera.document

enum class DocumentRejection {
    None,
    LowContrast,
    NoRegion,
    TouchesBorder,
    NotConvex,
    TooSmall,
    LowFill,
    BadAspect,
}
