package com.banaye.data

import android.content.Context
import com.banaye.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Contenu livré avec l'application : exercices, programmes, aliments et menus. Lu une seule fois, hors connexion. */
@Singleton class Catalog @Inject constructor(@ApplicationContext private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private fun read(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
    val exercises: List<Exercise> by lazy { json.decodeFromString(read("exercices.json")) }
    val byId: Map<String, Exercise> by lazy { exercises.associateBy { it.id } }
    val foods: List<Food> by lazy { json.decodeFromString<List<Food>>(read("aliments.json")).sortedBy { it.name } }
    val foodById: Map<String, Food> by lazy { foods.associateBy { it.id } }
    val programs: List<Program> by lazy { Programs.build(byId) }
    fun program(id: String?) = programs.firstOrNull { it.id == id }
    fun preload() { byId; foodById; programs }
}
