package ua.com.radiokot.photoprism.api.photos.model

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

/**
 * A row of the unmerged photo search limited to primary files:
 * one per photo, enough to count the photos and show their thumbnails.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
class PhotoPrismPrimaryFile
@JsonCreator
constructor(
    @JsonProperty("UID")
    val photoUid: String,
    @JsonProperty("Hash")
    val hash: String,
)
