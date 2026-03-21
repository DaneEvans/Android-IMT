package goneepic.imt.data.repository

import goneepic.imt.data.local.PersonDao
import goneepic.imt.data.local.PersonEntity
import goneepic.imt.data.local.StatusDao
import goneepic.imt.data.local.StatusEntity
import goneepic.imt.data.model.Person
import goneepic.imt.data.model.Status
import goneepic.imt.meshtastic.MeshtasticCommunicator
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
        meshtasticCommunicator.sendSetupChange(
            changeType = "ADD_PERSON",
            details = mapOf(
                "personId" to person.id,
                "personName" to person.name,
            )
        )
    }

    suspend fun removePerson(personId: String) {
        personDao.deletePersonById(personId)
        meshtasticCommunicator.sendSetupChange(
            changeType = "REMOVE_PERSON",
            details = mapOf("personId" to personId)
        )
    }

    suspend fun updatePersonStatus(person: Person, status: Status) {
        personDao.updatePersonStatus(person.id, status.id, System.currentTimeMillis())
        meshtasticCommunicator.sendStatusUpdate(person, status)
    }

    suspend fun addStatus(status: Status) {
        statusDao.insertStatus(StatusEntity.fromDomain(status))
        meshtasticCommunicator.sendSetupChange(
            changeType = "ADD_STATUS",
            details = mapOf(
                "statusId" to status.id,
                "statusName" to status.name,
                "colorHex" to status.colorHex,
            )
        )
    }

    suspend fun removeStatus(statusId: String) {
        statusDao.deleteStatusById(statusId)
        meshtasticCommunicator.sendSetupChange(
            changeType = "REMOVE_STATUS",
            details = mapOf("statusId" to statusId)
        )
    }
}


