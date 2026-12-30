package com.twinlore.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "vault_notes",
    foreignKeys = [ForeignKey(
        entity = VaultEntity::class,
        parentColumns = ["id"],
        childColumns = ["vaultId"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class VaultNote(
    @PrimaryKey val vaultId: String,
    val body: String = "",
    val tint: Int = 0,
)
