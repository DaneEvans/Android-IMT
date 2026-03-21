package com.daneevans.imt.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.daneevans.imt.data.model.Status

@Entity(tableName = "statuses")
data class StatusEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String
) {
    fun toDomain() = Status(id, name, colorHex)

    companion object {
        fun fromDomain(status: Status) = StatusEntity(
            id = status.id,
            name = status.name,
            colorHex = status.colorHex
        )
    }
}
