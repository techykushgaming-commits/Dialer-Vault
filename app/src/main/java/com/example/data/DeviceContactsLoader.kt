package com.example.data

import android.content.Context
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactPhoneNumber(
  val number: String,
  val normalizedKey: String,
  val label: String,
)

data class DeviceContact(
  val id: Long,
  val displayName: String,
  val photoUri: String?,
  val isStarred: Boolean,
  val phoneNumbers: List<ContactPhoneNumber>,
) {
  val primaryNumber: String
    get() = phoneNumbers.firstOrNull()?.number.orEmpty()
}

object DeviceContactsLoader {
  suspend fun loadContacts(context: Context): List<DeviceContact> =
    withContext(Dispatchers.IO) {
      val grouped = linkedMapOf<Long, MutableContact>()
      val projection =
        arrayOf(
          ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
          ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
          ContactsContract.CommonDataKinds.Phone.NUMBER,
          ContactsContract.CommonDataKinds.Phone.TYPE,
          ContactsContract.CommonDataKinds.Phone.LABEL,
          ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
          ContactsContract.CommonDataKinds.Phone.STARRED,
        )

      try {
        context.contentResolver
          .query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
          )
          ?.use { cursor ->
            val idIdx =
              cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
            val nameIdx =
              cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
            val numberIdx =
              cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
            val labelIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)
            val photoIdx =
              cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
            val starredIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)

            while (cursor.moveToNext()) {
              val contactId = if (idIdx >= 0) cursor.getLong(idIdx) else continue
              val rawNumber = if (numberIdx >= 0) cursor.getString(numberIdx)?.trim() else null
              if (rawNumber.isNullOrEmpty()) continue

              val displayName =
                (if (nameIdx >= 0) cursor.getString(nameIdx)?.trim() else null)
                  .takeUnless { it.isNullOrEmpty() } ?: rawNumber
              val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else 0
              val customLabel = if (labelIdx >= 0) cursor.getString(labelIdx) else null
              val label =
                ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                    context.resources,
                    type,
                    customLabel,
                  )
                  .toString()
              val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
              val starred = if (starredIdx >= 0) cursor.getInt(starredIdx) == 1 else false

              val normalized = rawNumber.filter { it.isDigit() || it == '+' }
              val entry =
                grouped.getOrPut(contactId) {
                  MutableContact(
                    id = contactId,
                    displayName = displayName,
                    photoUri = photoUri,
                    isStarred = starred,
                  )
                }
              if (entry.numbers.none { it.normalizedKey == normalized }) {
                entry.numbers.add(
                  ContactPhoneNumber(
                    number = rawNumber,
                    normalizedKey = normalized,
                    label = label,
                  )
                )
              }
            }
          }
      } catch (_: SecurityException) {
        return@withContext emptyList()
      } catch (_: Exception) {
        return@withContext emptyList()
      }

      grouped.values.map {
        DeviceContact(
          id = it.id,
          displayName = it.displayName,
          photoUri = it.photoUri,
          isStarred = it.isStarred,
          phoneNumbers = it.numbers.toList(),
        )
      }
    }

  private class MutableContact(
    val id: Long,
    val displayName: String,
    val photoUri: String?,
    val isStarred: Boolean,
    val numbers: MutableList<ContactPhoneNumber> = mutableListOf(),
  )
}
