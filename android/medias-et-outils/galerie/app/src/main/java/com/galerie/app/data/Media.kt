package com.galerie.app.data

import android.net.Uri

data class Media(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mime: String,
    val isVideo: Boolean,
    /** Date de capture en ms (repli sur la date de modification). */
    val date: Long,
    val dateAdded: Long,
    val dateModified: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val duration: Long,
    val bucketId: Long,
    val bucketName: String,
    val relativePath: String,
    val isFavorite: Boolean,
    /** Pour la corbeille : date de suppression définitive (ms). */
    val dateExpires: Long,
) {
    val pixels: Long get() = width.toLong() * height
    val isGif: Boolean get() = mime == "image/gif"
    val isScreenshot: Boolean
        get() = relativePath.contains("screenshot", true) || bucketName.contains("screenshot", true) ||
            bucketName.contains("capture", true) || relativePath.contains("screen", true)
    val isPanorama: Boolean
        get() = !isVideo && width > height && height > 0 && !isScreenshot &&
            width.toFloat() / height >= 2.4f
    val isHd: Boolean get() = if (isVideo) pixels >= 1920L * 1080 else pixels >= 12_000_000L
}

data class Album(
    val id: Long,
    /** Dossiers fusionnés sous un même nom (ex. plusieurs « Camera »). */
    val bucketIds: Set<Long>,
    val name: String,
    val relativePath: String,
    val cover: Media,
    val count: Int,
    val size: Long,
    val latest: Long,
)

/** Identifiant MediaStore d'une adresse content://media/<volume>/<images|video|file>/…/<id>, sinon null. */
fun mediaStoreId(uri: Uri): Long? {
    val p = uri.pathSegments
    if (uri.scheme != "content" || uri.authority != "media" || p.size < 3 || p[1] !in setOf("images", "video", "file")) return null
    return p.last().toLongOrNull()
}

/** Vrai si l'adresse reçue d'une autre appli désigne ce média (identifiant MediaStore ou chemin de fichier). */
fun Media.matches(uri: Uri): Boolean {
    if (uri.scheme == "content") return mediaStoreId(uri) == id
    return uri.scheme == "file" && name.isNotEmpty() && uri.path?.endsWith("/$relativePath$name") == true
}
