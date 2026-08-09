package com.nova.core.database.repository

import com.nova.core.database.dao.TagDao
import com.nova.core.database.entities.TagEntity
import com.nova.core.database.mapper.toDomain
import com.nova.core.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface TagRepository {
    fun observeTags(): Flow<List<Tag>>

    /** Returns the existing tag id if [name] already exists (case-insensitive), else creates it. */
    suspend fun getOrCreate(name: String, color: Int): Long
    suspend fun getAll(): List<Tag>
    suspend fun delete(tagId: Long)
    suspend fun deleteAll()
}

@Singleton
class TagRepositoryImpl @Inject constructor(
    private val dao: TagDao,
) : TagRepository {
    override fun observeTags(): Flow<List<Tag>> = dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getOrCreate(name: String, color: Int): Long =
        dao.findByName(name)?.id ?: dao.insert(TagEntity(name = name, color = color))

    override suspend fun getAll(): List<Tag> = dao.getAll().map { it.toDomain() }

    override suspend fun delete(tagId: Long) = dao.deleteById(tagId)

    override suspend fun deleteAll() = dao.deleteAll()
}
