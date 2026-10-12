package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.place.PlaceCard
import kotlinx.serialization.Serializable

/**
 * The finalize body of a place. `place.schemas.ts` is the contract.
 *
 * **No default values**, for the reason written out in [ReservationDraftDto]: the server declares
 * every key `.nullable()` and not `.optional()`, so a missing key is a 422.
 *
 * The draft of a place needs no DTO. Its wire shape, `{ candidates: [{ name, address, note }] }`,
 * is the shape of [com.dong.remna.core.domain.place.PlaceDraft], which is decoded directly.
 */
@Serializable
data class PlaceBodyDto(val name: String?, val address: String?, val note: String?)

/** The values as the user typed them. The server trims them and turns a blank one into null. */
fun PlaceCard.toBody(): PlaceBodyDto = PlaceBodyDto(name = name, address = address, note = note)
