package com.daneevans.imt.data.repository

import com.daneevans.imt.data.local.PersonDao
import com.daneevans.imt.data.local.PersonEntity
import com.daneevans.imt.data.local.StatusDao
import com.daneevans.imt.data.local.StatusEntity
import com.daneevans.imt.data.model.Person
import com.daneevans.imt.data.model.Status
import com.daneevans.imt.meshtastic.MeshtasticCommunicator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StatusRepository @Inject constructor(
    private val personDao: PersonDao,
    private val statusDao: StatusDao,
    private val meshtasticCommunicator: MeshtasticCommunicator
) {
    fun getAllPersons(): Flow<List<Person>> =
        personDao.getAllPersons().map { entities -> entities.map { it.toDomain() } }

    fun getAllStatuses(): Flow<List<Status>> =
        statusDao.getAllStatuses().map { entities -> entities.map { it.toDomain() } }

    suspend fun addPerson(person: Person) {
        personDao.insertPerson(PersonEntity.fromDomain(person))
    }

    suspend fun removePerson(personId: String) {
        personDao.deletePersonById(personId)
    }

    suspend fun updatePersonStatus(person: Person, status: Status) {
        personDao.updatePersonStatus(person.id, status.id, System.currentTimeMillis())
        meshtasticCommunicator.sendStatusUpdate(person, status)
    }

    suspend fun addStatus(status: Status) {
        statusDao.insertStatus(StatusEntity.fromDomain(status))
    }

    suspend fun removeStatus(statusId: String) {
        statusDao.deleteStatusById(statusId)
    }
}
