package com.meucuidado.domain

import com.meucuidado.data.db.entity.ProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileFilterTest {

    private fun profile(
        name: String,
        species: String = "DOG",
        breed: String? = null,
        customSpecies: String? = null
    ) = ProfileEntity(
        name = name,
        species = species,
        breed = breed,
        customSpecies = customSpecies,
        weightKg = 5.0,
        sex = "MALE"
    )

    @Test
    fun `busca por nome ignora acento e maiusculas`() {
        val luna = profile("Luná")
        assertTrue(ProfileFilter.matches(luna, "LUNA", null))
        assertTrue(ProfileFilter.matches(luna, "  lun ", null))
        assertFalse(ProfileFilter.matches(luna, "rex", null))
    }

    @Test
    fun `busca tambem encontra pela raca`() {
        val poodle = profile("Bolinha", breed = "Poodle")
        assertTrue(ProfileFilter.matches(poodle, "pood", null))
        assertFalse(ProfileFilter.matches(profile("Bolinha"), "pood", null))
    }

    @Test
    fun `busca tambem encontra pelo nome da especie`() {
        val rex = profile("Rex", species = "DOG")
        assertTrue(ProfileFilter.matches(rex, "cachorro", null, "Cachorro"))
        assertTrue(ProfileFilter.matches(rex, "DOG", null, "Dog"))
        assertFalse(ProfileFilter.matches(rex, "gato", null, "Cachorro"))
    }

    @Test
    fun `filtro de especie separa os profiles`() {
        val dog = profile("Rex", species = "DOG")
        val cat = profile("Mia", species = "CAT")

        assertTrue(ProfileFilter.matches(dog, "", "DOG"))
        assertFalse(ProfileFilter.matches(cat, "", "DOG"))
        assertTrue(ProfileFilter.matches(cat, "", null))
    }

    @Test
    fun `especie OTHER usa o nome personalizado como filtro`() {
        val furao = profile("Zé", species = "OTHER", customSpecies = "Furão")
        val chinchila = profile("Nina", species = "OTHER", customSpecies = "Chinchila")

        assertEquals("OTHER:furao", ProfileFilter.speciesKey(furao))
        assertFalse(ProfileFilter.matches(chinchila, "", ProfileFilter.speciesKey(furao)))
        assertTrue(ProfileFilter.matches(furao, "", ProfileFilter.speciesKey(furao)))
    }

    @Test
    fun `texto e especie juntos precisam bater os dois`() {
        val rex = profile("Rex", species = "DOG")
        assertTrue(ProfileFilter.matches(rex, "re", "DOG"))
        assertFalse(ProfileFilter.matches(rex, "re", "CAT"))
        assertFalse(ProfileFilter.matches(rex, "mia", "DOG"))
    }
}
