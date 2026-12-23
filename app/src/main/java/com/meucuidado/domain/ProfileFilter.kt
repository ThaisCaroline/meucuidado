package com.meucuidado.domain

import com.meucuidado.data.db.entity.ProfileEntity
import java.text.Normalizer
import java.util.Locale

// Filtro da lista de perfis na tela inicial: busca por nome ou raça e filtro por espécie.
// Pensado para quem cadastra muitos perfis (ex.: petshop), para não ter que rolar a lista toda.
object ProfileFilter {

    // Expressões compiladas uma vez só (são usadas a cada item da lista)
    private val accentMarks = Regex("\\p{Mn}+")
    private val spaces = Regex("\\s+")

    // Texto para busca: sem acento, sem maiúsculas e com espaços simples
    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(accentMarks, "")
            .trim()
            .replace(spaces, " ")

    // Chave da espécie para o filtro. "OTHER" usa o nome personalizado (ex.: "Furão"),
    // então dois perfis "OTHER" com nomes diferentes viram filtros diferentes.
    fun speciesKey(profile: ProfileEntity): String =
        if (profile.species == "OTHER") "OTHER:" + normalize(profile.customSpecies.orEmpty()) else profile.species

    // Nome, raça ou espécie contém o texto digitado, e (se houver) a espécie selecionada bate.
    // speciesLabel é o nome da espécie como aparece na tela (ex.: "Cachorro" ou "Dog"), para a busca bater com o que o usuário vê.
    fun matches(
        profile: ProfileEntity,
        query: String,
        selectedSpeciesKey: String?,
        speciesLabel: String = ""
    ): Boolean {
        if (selectedSpeciesKey != null && speciesKey(profile) != selectedSpeciesKey) return false
        val q = normalize(query)
        if (q.isEmpty()) return true
        return normalize(profile.name).contains(q) ||
            normalize(profile.breed.orEmpty()).contains(q) ||
            normalize(speciesLabel).contains(q)
    }
}
