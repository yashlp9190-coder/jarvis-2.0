package com.example.data

data class ModuleSummary(
    val moduleNumber: Int,
    val moduleName: String,
    val totalCount: Int,
    val implementedCount: Int,
    val partialCount: Int,
    val plannedCount: Int,
    val verifiedCount: Int,
)

object FeatureRegistry {
    val allCapabilities: List<CapabilitySpec> by lazy {
        registryPart1 + registryPart2
    }

    val moduleNames: List<Pair<Int, String>> by lazy {
        allCapabilities
            .groupBy { it.moduleNumber }
            .toSortedMap()
            .map { (num, items) -> num to items.first().moduleName }
    }

    fun resolveWithOverrides(overrides: List<FeatureOverride>): List<CapabilitySpec> {
        if (overrides.isEmpty()) return allCapabilities
        val map = overrides.associateBy { it.featureId }
        return allCapabilities.map { spec ->
            val ov = map[spec.id] ?: return@map spec
            val impl = ImplementationStatus.entries.firstOrNull { it.name == ov.implementationStatus }
                ?: spec.implementationStatus
            val test = TestingStatus.entries.firstOrNull { it.name == ov.testingStatus }
                ?: spec.testingStatus
            spec.copy(implementationStatus = impl, testingStatus = test)
        }
    }

    fun buildModuleSummaries(specs: List<CapabilitySpec>): List<ModuleSummary> =
        specs.groupBy { it.moduleNumber }
            .toSortedMap()
            .map { (num, items) ->
                ModuleSummary(
                    moduleNumber = num,
                    moduleName = items.first().moduleName,
                    totalCount = items.size,
                    implementedCount = items.count { it.implementationStatus == ImplementationStatus.IMPLEMENTED },
                    partialCount = items.count { it.implementationStatus == ImplementationStatus.PARTIAL },
                    plannedCount = items.count { it.implementationStatus == ImplementationStatus.PLANNED },
                    verifiedCount = items.count { it.testingStatus == TestingStatus.VERIFIED },
                )
            }
}
