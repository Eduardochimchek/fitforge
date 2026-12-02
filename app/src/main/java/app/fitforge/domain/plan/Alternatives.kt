package app.fitforge.domain.plan

import app.fitforge.domain.model.Category
import app.fitforge.domain.model.Exercise

object Alternatives {
    val NO_EQUIPMENT = setOf("nenhum", "colchonete", "banco_cadeira")

    fun needsEquipment(e: Exercise): Boolean = e.equipment.code !in NO_EQUIPMENT

    private fun family(c: Category) = when (c) {
        Category.MUSCULACAO, Category.CALISTENIA -> 0
        Category.HIIT, Category.CARDIO -> 1
        Category.MOBILIDADE -> 2
    }

    fun forExercise(target: Exercise, all: List<Exercise>): List<Exercise> {
        val byId = all.associateBy { it.id }
        val slotIds = PlanGenerator.CANDIDATES.values.filter { target.id in it }.flatten().distinct().filter { it != target.id }
        val fromSlots = slotIds.mapNotNull { byId[it] }
        val muscle = target.primaryMuscles.firstOrNull()
        val similar = if (muscle == null) emptyList() else all.asSequence()
            .filter { it.id != target.id && it.id !in slotIds && muscle in it.primaryMuscles && family(it.category) == family(target.category) }
            .sortedWith(
                compareByDescending<Exercise> { it.translated }
                    .thenByDescending { it.hasVisual }
                    .thenByDescending { it.primaryMuscles.size == 1 }
                    .thenBy { it.name },
            )
            .toList()
        return fromSlots + similar
    }

    fun withoutEquipment(target: Exercise, all: List<Exercise>): Exercise? {
        val all0 = forExercise(target, all).filter { !needsEquipment(it) }
        val options = all0.filter { it.level.bars <= target.level.bars }.ifEmpty { all0 }
        return options.firstOrNull { it.translated && it.timeBased == target.timeBased }
            ?: options.firstOrNull { it.translated }
            ?: options.firstOrNull()
    }
}
