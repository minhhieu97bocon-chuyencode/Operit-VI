package com.ai.assistance.operit.ui.features.settings.utils

import com.ai.assistance.operit.data.model.ApiKeyAvailabilityStatus
import com.ai.assistance.operit.data.model.ApiKeyInfo
import com.ai.assistance.operit.data.model.ApiProviderType
import com.ai.assistance.operit.data.model.ModelConfigDefaults
import com.ai.assistance.operit.data.preferences.ModelConfigManager
import kotlinx.coroutines.flow.first
import java.util.UUID

enum class EnvPresetCategory(
    val displayName: String,
    val priority: Int,
    val providerType: ApiProviderType,
    val defaultEndpoint: String,
    val defaultModel: String,
    val configTitle: String
) {
    GOOGLE_GEMINI(
        displayName = "Google Gemini",
        priority = 1,
        providerType = ApiProviderType.GOOGLE,
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta/models",
        defaultModel = "gemini-2.5-flash",
        configTitle = "Gemini (Auto .env)"
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        priority = 2,
        providerType = ApiProviderType.OPENROUTER,
        defaultEndpoint = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "anthropic/claude-sonnet-4",
        configTitle = "OpenRouter (Auto .env)"
    ),
    NVIDIA_NIM(
        displayName = "NVIDIA NIM",
        priority = 3,
        providerType = ApiProviderType.NVIDIA,
        defaultEndpoint = "https://integrate.api.nvidia.com/v1/chat/completions",
        defaultModel = "deepseek-ai/deepseek-v3.2",
        configTitle = "NVIDIA NIM (Auto .env)"
    ),
    CLOUDFLARE_AI(
        displayName = "Cloudflare Workers AI",
        priority = 4,
        providerType = ApiProviderType.OPENAI_GENERIC,
        defaultEndpoint = "https://api.cloudflare.com/client/v4/accounts/{ACCOUNT_ID}/ai/v1/chat/completions",
        defaultModel = "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
        configTitle = "Cloudflare AI (Auto .env)"
    ),
    ZAI_ZHIPU(
        displayName = "ZAI / Zhipu GLM",
        priority = 5,
        providerType = ApiProviderType.ZHIPU,
        defaultEndpoint = "https://open.bigmodel.cn/api/paas/v4/chat/completions",
        defaultModel = "glm-4.5-flash",
        configTitle = "ZAI GLM (Auto .env)"
    ),
    TOKENROUTER(
        displayName = "TokenRouter",
        priority = 6,
        providerType = ApiProviderType.OPENAI_GENERIC,
        defaultEndpoint = "https://api.tokenrouter.io/v1/chat/completions",
        defaultModel = "gpt-4o-mini",
        configTitle = "TokenRouter (Auto .env)"
    ),
    GROQ(
        displayName = "Groq",
        priority = 7,
        providerType = ApiProviderType.OPENAI_GENERIC,
        defaultEndpoint = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "llama-3.3-70b-versatile",
        configTitle = "Groq (Auto .env)"
    ),
    OPENAI(
        displayName = "OpenAI",
        priority = 8,
        providerType = ApiProviderType.OPENAI,
        defaultEndpoint = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-4.1-mini",
        configTitle = "OpenAI (Auto .env)"
    ),
    ANTHROPIC(
        displayName = "Anthropic Claude",
        priority = 9,
        providerType = ApiProviderType.ANTHROPIC,
        defaultEndpoint = "https://api.anthropic.com/v1/messages",
        defaultModel = "claude-sonnet-4-20250514",
        configTitle = "Claude (Auto .env)"
    ),
    DEEPSEEK(
        displayName = "DeepSeek",
        priority = 10,
        providerType = ApiProviderType.DEEPSEEK,
        defaultEndpoint = "https://api.deepseek.com/v1/chat/completions",
        defaultModel = "deepseek-chat",
        configTitle = "DeepSeek (Auto .env)"
    ),
    MISTRAL(
        displayName = "Mistral AI",
        priority = 11,
        providerType = ApiProviderType.MISTRAL,
        defaultEndpoint = "https://api.mistral.ai/v1/chat/completions",
        defaultModel = "mistral-large-latest",
        configTitle = "Mistral (Auto .env)"
    ),
    XAI(
        displayName = "xAI Grok",
        priority = 12,
        providerType = ApiProviderType.XAI,
        defaultEndpoint = "https://api.x.ai/v1/chat/completions",
        defaultModel = "grok-3-mini",
        configTitle = "xAI Grok (Auto .env)"
    ),
    SILICONFLOW(
        displayName = "SiliconFlow",
        priority = 13,
        providerType = ApiProviderType.SILICONFLOW,
        defaultEndpoint = "https://api.siliconflow.cn/v1/chat/completions",
        defaultModel = "Qwen/Qwen2.5-72B-Instruct",
        configTitle = "SiliconFlow (Auto .env)"
    ),
    CUSTOM_OPENAI(
        displayName = "Custom OpenAI",
        priority = 99,
        providerType = ApiProviderType.OPENAI_GENERIC,
        defaultEndpoint = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-4o-mini",
        configTitle = "Custom API (Auto .env)"
    )
}

data class ParsedEnvKeyEntry(
    val envVarName: String,
    val keyValue: String
)

data class EnvProviderGroup(
    val category: EnvPresetCategory,
    val endpoint: String,
    val modelName: String,
    val keys: List<ParsedEnvKeyEntry>,
    val isSelected: Boolean = true
)

data class EnvImportSummary(
    val createdConfigs: Int,
    val updatedConfigs: Int,
    val totalKeysImported: Int,
    val lastSelectedConfigId: String?
)

object EnvConfigImporter {

    private val placeholderMarkers = listOf(
        "your_api_key", "your-api-key", "replace_me", "changeme", "placeholder",
        "sk-xxx", "aiza-xxx", "insert_key", "example", "test_key", "dummy"
    )

    fun parseEnvToGroups(rawEnv: String): List<EnvProviderGroup> {
        val kvMap = linkedMapOf<String, String>()
        rawEnv.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach

            val withoutExport = if (trimmed.startsWith("export ")) {
                trimmed.removePrefix("export ").trim()
            } else {
                trimmed
            }

            val eqIdx = withoutExport.indexOf('=')
            if (eqIdx <= 0) return@forEach

            val key = withoutExport.substring(0, eqIdx).trim()
            var value = withoutExport.substring(eqIdx + 1).trim()

            value = stripQuotesAndComments(value)
            if (key.isNotEmpty() && value.isNotEmpty()) {
                kvMap[key] = value
            }
        }

        if (kvMap.isEmpty()) return emptyList()

        val cloudflareAccountId = kvMap.entries.firstOrNull { (k, _) ->
            k.equals("CLOUDFLARE_ACCOUNT_ID", true) || k.equals("CF_ACCOUNT_ID", true)
        }?.value.orEmpty()

        val globalBaseUrl = kvMap.entries.firstOrNull { (k, _) ->
            k.equals("OPENAI_BASE_URL", true) ||
                k.equals("BASE_URL", true) ||
                k.equals("API_BASE_URL", true) ||
                k.equals("API_ENDPOINT", true)
        }?.value.orEmpty()

        val groupedEntries = linkedMapOf<EnvPresetCategory, MutableList<ParsedEnvKeyEntry>>()
        val seenKeysPerCategory = linkedMapOf<EnvPresetCategory, MutableSet<String>>()

        kvMap.forEach { (varName, rawValue) ->
            if (!looksLikeApiKeyVariable(varName, rawValue)) return@forEach

            val tokens = rawValue.split(',', ';', '\n')
                .map { it.trim() }
                .filter { isValidApiKeyToken(it) }

            if (tokens.isEmpty()) return@forEach

            tokens.forEachIndexed { idx, token ->
                val category = classifyKey(varName, token)
                val seen = seenKeysPerCategory.getOrPut(category) { mutableSetOf() }
                if (seen.add(token)) {
                    val label = if (tokens.size > 1) "${varName}#${idx + 1}" else varName
                    groupedEntries.getOrPut(category) { mutableListOf() }
                        .add(ParsedEnvKeyEntry(envVarName = label, keyValue = token))
                }
            }
        }

        return groupedEntries.entries
            .map { (category, entries) ->
                val resolvedEndpoint = resolveEndpoint(category, kvMap, cloudflareAccountId, globalBaseUrl)
                val resolvedModel = resolveModel(category, kvMap)
                EnvProviderGroup(
                    category = category,
                    endpoint = resolvedEndpoint,
                    modelName = resolvedModel,
                    keys = entries,
                    isSelected = true
                )
            }
            .sortedWith(
                compareBy<EnvProviderGroup> { it.category.priority }
                    .thenByDescending { it.keys.size }
            )
    }

    private fun stripQuotesAndComments(raw: String): String {
        if (raw.isEmpty()) return ""
        val first = raw.first()
        if ((first == '"' || first == '\'') && raw.length >= 2) {
            val endQuote = raw.indexOf(first, startIndex = 1)
            if (endQuote > 0) {
                return raw.substring(1, endQuote).trim()
            }
        }
        val hashIdx = raw.indexOf(" #")
        val cleaned = if (hashIdx >= 0) raw.substring(0, hashIdx) else raw
        return cleaned.trim().trim('"', '\'')
    }

    private fun looksLikeApiKeyVariable(varName: String, value: String): Boolean {
        val upper = varName.uppercase()
        if (upper.endsWith("_URL") ||
            upper.endsWith("_ENDPOINT") ||
            upper.endsWith("_MODEL") ||
            upper.endsWith("_ACCOUNT_ID") ||
            upper == "PORT" ||
            upper == "HOST" ||
            upper == "DEBUG"
        ) {
            return false
        }
        val nameLooksLikeKey = upper.contains("KEY") ||
            upper.contains("TOKEN") ||
            upper.contains("SECRET") ||
            upper.contains("API")
        val valueLooksLikeKey = value.startsWith("AIza") ||
            value.startsWith("sk-") ||
            value.startsWith("nvapi-") ||
            value.startsWith("gsk_")
        return nameLooksLikeKey || valueLooksLikeKey
    }

    private fun isValidApiKeyToken(token: String): Boolean {
        if (token.length < 12) return false
        val lower = token.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) return false
        if (lower.startsWith("<") && lower.endsWith(">")) return false
        return placeholderMarkers.none { lower.contains(it) }
    }

    private fun classifyKey(varName: String, keyValue: String): EnvPresetCategory {
        val upper = varName.uppercase()
        return when {
            upper.contains("GEMINI") || upper.contains("GOOGLE") || keyValue.startsWith("AIza") ->
                EnvPresetCategory.GOOGLE_GEMINI
            upper.contains("OPENROUTER") || keyValue.startsWith("sk-or-") ->
                EnvPresetCategory.OPENROUTER
            upper.contains("NVIDIA") || upper.contains("NVAPI") || keyValue.startsWith("nvapi-") ->
                EnvPresetCategory.NVIDIA_NIM
            upper.contains("CLOUDFLARE") || upper.startsWith("CF_") ->
                EnvPresetCategory.CLOUDFLARE_AI
            upper.contains("ZAI") || upper.contains("ZHIPU") || upper.contains("GLM") ->
                EnvPresetCategory.ZAI_ZHIPU
            upper.contains("TOKENROUTER") ->
                EnvPresetCategory.TOKENROUTER
            upper.contains("GROQ") || keyValue.startsWith("gsk_") ->
                EnvPresetCategory.GROQ
            upper.contains("ANTHROPIC") || upper.contains("CLAUDE") || keyValue.startsWith("sk-ant-") ->
                EnvPresetCategory.ANTHROPIC
            upper.contains("DEEPSEEK") ->
                EnvPresetCategory.DEEPSEEK
            upper.contains("MISTRAL") ->
                EnvPresetCategory.MISTRAL
            upper.contains("XAI") || upper.contains("GROK") ->
                EnvPresetCategory.XAI
            upper.contains("SILICONFLOW") ->
                EnvPresetCategory.SILICONFLOW
            upper.contains("OPENAI") || keyValue.startsWith("sk-proj-") ->
                EnvPresetCategory.OPENAI
            else -> EnvPresetCategory.CUSTOM_OPENAI
        }
    }

    private fun resolveEndpoint(
        category: EnvPresetCategory,
        kvMap: Map<String, String>,
        cloudflareAccountId: String,
        globalBaseUrl: String
    ): String {
        val prefix = when (category) {
            EnvPresetCategory.GOOGLE_GEMINI -> listOf("GEMINI_BASE_URL", "GEMINI_ENDPOINT", "GOOGLE_BASE_URL")
            EnvPresetCategory.OPENROUTER -> listOf("OPENROUTER_BASE_URL", "OPENROUTER_ENDPOINT")
            EnvPresetCategory.NVIDIA_NIM -> listOf("NVIDIA_BASE_URL", "NVIDIA_ENDPOINT")
            EnvPresetCategory.CLOUDFLARE_AI -> listOf("CLOUDFLARE_BASE_URL", "CF_BASE_URL")
            EnvPresetCategory.ZAI_ZHIPU -> listOf("ZAI_BASE_URL", "ZHIPU_BASE_URL")
            EnvPresetCategory.TOKENROUTER -> listOf("TOKENROUTER_BASE_URL")
            EnvPresetCategory.GROQ -> listOf("GROQ_BASE_URL")
            EnvPresetCategory.OPENAI -> listOf("OPENAI_BASE_URL", "OPENAI_API_BASE")
            EnvPresetCategory.ANTHROPIC -> listOf("ANTHROPIC_BASE_URL")
            EnvPresetCategory.DEEPSEEK -> listOf("DEEPSEEK_BASE_URL")
            EnvPresetCategory.MISTRAL -> listOf("MISTRAL_BASE_URL")
            EnvPresetCategory.XAI -> listOf("XAI_BASE_URL")
            EnvPresetCategory.SILICONFLOW -> listOf("SILICONFLOW_BASE_URL")
            EnvPresetCategory.CUSTOM_OPENAI -> listOf("CUSTOM_BASE_URL", "BASE_URL", "API_BASE_URL")
        }

        val explicit = prefix.firstNotNullOfOrNull { key ->
            kvMap.entries.firstOrNull { it.key.equals(key, true) }?.value
        }
        if (!explicit.isNullOrBlank()) return explicit

        if (category == EnvPresetCategory.CLOUDFLARE_AI && cloudflareAccountId.isNotBlank()) {
            return category.defaultEndpoint.replace("{ACCOUNT_ID}", cloudflareAccountId)
        }
        if (category == EnvPresetCategory.CUSTOM_OPENAI && globalBaseUrl.isNotBlank()) {
            return globalBaseUrl
        }
        return category.defaultEndpoint
    }

    private fun resolveModel(
        category: EnvPresetCategory,
        kvMap: Map<String, String>
    ): String {
        val modelKeys = when (category) {
            EnvPresetCategory.GOOGLE_GEMINI -> listOf("GEMINI_MODEL", "GOOGLE_MODEL")
            EnvPresetCategory.OPENROUTER -> listOf("OPENROUTER_MODEL")
            EnvPresetCategory.NVIDIA_NIM -> listOf("NVIDIA_MODEL")
            EnvPresetCategory.CLOUDFLARE_AI -> listOf("CLOUDFLARE_MODEL", "CF_MODEL")
            EnvPresetCategory.ZAI_ZHIPU -> listOf("ZAI_MODEL", "ZHIPU_MODEL", "GLM_MODEL")
            EnvPresetCategory.TOKENROUTER -> listOf("TOKENROUTER_MODEL")
            EnvPresetCategory.GROQ -> listOf("GROQ_MODEL")
            EnvPresetCategory.OPENAI -> listOf("OPENAI_MODEL")
            EnvPresetCategory.ANTHROPIC -> listOf("ANTHROPIC_MODEL", "CLAUDE_MODEL")
            EnvPresetCategory.DEEPSEEK -> listOf("DEEPSEEK_MODEL")
            EnvPresetCategory.MISTRAL -> listOf("MISTRAL_MODEL")
            EnvPresetCategory.XAI -> listOf("XAI_MODEL", "GROK_MODEL")
            EnvPresetCategory.SILICONFLOW -> listOf("SILICONFLOW_MODEL")
            EnvPresetCategory.CUSTOM_OPENAI -> listOf("CUSTOM_MODEL", "DEFAULT_MODEL")
        }
        return modelKeys.firstNotNullOfOrNull { key ->
            kvMap.entries.firstOrNull { it.key.equals(key, true) }?.value
        } ?: category.defaultModel
    }

    suspend fun importGroups(
        configManager: ModelConfigManager,
        groups: List<EnvProviderGroup>
    ): EnvImportSummary {
        val selected = groups.filter { it.isSelected && it.keys.isNotEmpty() }
            .sortedBy { it.category.priority }
        if (selected.isEmpty()) {
            return EnvImportSummary(0, 0, 0, null)
        }

        val existingIds = configManager.configListFlow.first()
        val existingConfigs = existingIds.mapNotNull { id ->
            runCatching { configManager.getModelConfigFlow(id).first() }.getOrNull()
        }

        var created = 0
        var updated = 0
        var totalKeys = 0
        var lastConfigId: String? = null

        for (group in selected) {
            val matching = existingConfigs.firstOrNull {
                it.name.equals(group.category.configTitle, ignoreCase = true)
            }
            val configId = if (matching != null) {
                updated++
                matching.id
            } else {
                created++
                configManager.createConfig(group.category.configTitle)
            }

            val existingModel = matching ?: configManager.getModelConfigFlow(configId).first()
            val primaryKey = group.keys.first().keyValue

            val existingPoolByKey = existingModel.apiKeyPool.associateBy { it.key }
            val mergedPool = existingModel.apiKeyPool.toMutableList()
            group.keys.forEach { entry ->
                if (!existingPoolByKey.containsKey(entry.keyValue)) {
                    mergedPool.add(
                        ApiKeyInfo(
                            id = UUID.randomUUID().toString(),
                            key = entry.keyValue,
                            name = entry.envVarName,
                            isEnabled = true,
                            availabilityStatus = ApiKeyAvailabilityStatus.UNTESTED
                        )
                    )
                }
            }

            configManager.updateApiSettingsFull(
                configId = configId,
                apiKey = primaryKey,
                apiEndpoint = group.endpoint,
                modelName = group.modelName,
                apiProviderType = group.category.providerType,
                apiProviderTypeId = group.category.providerType.name,
                mnnForwardType = existingModel.mnnForwardType,
                mnnThreadCount = existingModel.mnnThreadCount,
                llamaThreadCount = existingModel.llamaThreadCount,
                llamaContextSize = existingModel.llamaContextSize,
                llamaGpuLayers = existingModel.llamaGpuLayers,
                enableDirectImageProcessing = existingModel.enableDirectImageProcessing,
                enableDirectAudioProcessing = existingModel.enableDirectAudioProcessing,
                enableDirectVideoProcessing = existingModel.enableDirectVideoProcessing,
                enableGoogleSearch = existingModel.enableGoogleSearch,
                enableDeepSeekWebSearch = existingModel.enableDeepSeekWebSearch,
                enableCodexWebSearch = existingModel.enableCodexWebSearch,
                enableClaude1hPromptCache = existingModel.enableClaude1hPromptCache,
                enableToolCall = ModelConfigDefaults.DEFAULT_ENABLE_TOOL_CALL
            )

            configManager.updateApiKeyPoolSettings(
                configId = configId,
                useMultipleApiKeys = mergedPool.size > 1,
                apiKeyPool = mergedPool
            )

            totalKeys += group.keys.size
            lastConfigId = configId
        }

        return EnvImportSummary(
            createdConfigs = created,
            updatedConfigs = updated,
            totalKeysImported = totalKeys,
            lastSelectedConfigId = lastConfigId
        )
    }
}
