package com.mylife.efficiency.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mylife.efficiency.domain.model.CategoryType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "icon_key") val iconKey: String = "",
    @ColumnInfo(name = "color_argb") val colorArgb: Long = 0xFF6FD3B4,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    val type: CategoryType = CategoryType.BOTH,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
