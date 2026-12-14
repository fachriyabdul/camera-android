package id.fichy.core.storage.file.model

sealed interface StorageLocation {
    sealed interface Private : StorageLocation {
        data object Cache : Private
        data object Files : Private
    }
}
