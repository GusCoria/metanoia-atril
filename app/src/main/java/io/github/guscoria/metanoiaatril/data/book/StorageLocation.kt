package io.github.guscoria.metanoiaatril.data.book

/** Dónde está guardado el EPUB de un libro (RF-IMP-002). */
enum class StorageLocation {
    /** Copia dentro del almacenamiento privado de la app. */
    PRIVATE,

    /** Copia en una carpeta elegida por el usuario mediante SAF. */
    EXTERNAL,
}
