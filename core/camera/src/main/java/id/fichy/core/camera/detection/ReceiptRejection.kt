package id.fichy.core.camera.detection

enum class ReceiptRejection {
    None,
    LowContrast,
    NoRegion,
    TouchesBorder,
    NotConvex,
    TooSmall,
    LowFill,
    BadAspect,
}
