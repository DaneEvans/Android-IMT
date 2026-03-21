package com.daneevans.imt.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.daneevans.imt.data.model.Person

@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val statusId: String?,
    val lastUpdated: Long
) {
    fun toDomain() = Person(id, name, statusId, lastUpdated)

    companion object {
        fun fromDomain(person: Person) = PersonEntity(
            id = person.id,
            name = person.name,
            statusId = person.statusId,
            lastUpdated = person.lastUpdated
        )
    }
}
