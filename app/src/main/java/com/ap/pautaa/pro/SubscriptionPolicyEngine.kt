package com.ap.pautaa.pro

enum class UserPlan(val level: Int, val id: String) {
    GRATIS(0, "gratis"),
    INDIVIDUAL(1, "individual"),
    SUPER_TURMA(2, "turma"),
    SUPER_ESCOLA(3, "escola");

    companion object {
        fun fromId(id: String?): UserPlan {
            return when (id?.lowercase()?.trim()) {
                "individual" -> INDIVIDUAL
                "turma", "super_turma", "super turma", "classe" -> SUPER_TURMA
                "escola", "super_escola", "super escola" -> SUPER_ESCOLA
                else -> GRATIS
            }
        }
    }
}

enum class Feature {
    USO_OFFLINE_1_TURMA,
    IMPORTACAO_FOTO_IA,
    PDFS_TURMAS,
    MAPAS_TRIMESTRAIS,
    BACKUP_NUVEM,
    SALAS_COLABORATIVAS_ILIMITADAS,
    ATE_5_PROFESSORES,
    PROFESSORES_ILIMITADOS,
    PAINEL_ESCOLA
}

object SubscriptionPolicyEngine {

    fun getRequiredPlan(feature: Feature): UserPlan {
        return when (feature) {
            Feature.USO_OFFLINE_1_TURMA -> UserPlan.GRATIS
            Feature.IMPORTACAO_FOTO_IA,
            Feature.PDFS_TURMAS,
            Feature.MAPAS_TRIMESTRAIS,
            Feature.BACKUP_NUVEM -> UserPlan.INDIVIDUAL
            Feature.SALAS_COLABORATIVAS_ILIMITADAS,
            Feature.ATE_5_PROFESSORES -> UserPlan.SUPER_TURMA
            Feature.PROFESSORES_ILIMITADOS,
            Feature.PAINEL_ESCOLA -> UserPlan.SUPER_ESCOLA
        }
    }

    fun hasAccess(userPlan: UserPlan, feature: Feature): Boolean {
        val required = getRequiredPlan(feature)
        return userPlan.level >= required.level
    }

    fun hasAccess(userPlanId: String?, feature: Feature): Boolean {
        val plan = UserPlan.fromId(userPlanId)
        return hasAccess(plan, feature)
    }
}
