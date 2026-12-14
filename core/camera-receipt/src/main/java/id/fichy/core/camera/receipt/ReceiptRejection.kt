package id.fichy.core.camera.receipt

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
