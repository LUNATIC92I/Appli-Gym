package com.hbh.server

/** Toute la configuration vient de l'environnement. Aucun secret n'a de valeur par défaut. */
data class Config(
    val port: Int, val dbUrl: String, val dbUser: String, val dbPassword: String, val jwtSecret: String, val publicUrl: String, val trustProxy: Boolean,
    val aiKey: String?, val aiModel: String, val aiBaseUrl: String?, val aiEffort: String, val freeDaily: Int, val premiumDaily: Int, val smtp: Smtp?,
) {
    data class Smtp(val host: String, val port: Int, val user: String, val password: String, val from: String)
    init {
        require(jwtSecret.length >= 32) { "HBH_JWT_SECRET doit contenir au moins 32 caractères" }
        require(publicUrl.startsWith("https://") || publicUrl.startsWith("http://localhost")) { "HBH_PUBLIC_URL doit utiliser HTTPS" }
    }

    companion object {
        fun fromEnv(e: Map<String, String> = System.getenv()): Config {
            fun need(k: String) = e[k]?.takeIf { it.isNotBlank() } ?: error("Variable d'environnement manquante : $k")
            fun opt(k: String) = e[k]?.takeIf { it.isNotBlank() }
            return Config(
                port = opt("PORT")?.toInt() ?: 8080, dbUrl = need("HBH_DB_URL"), dbUser = need("HBH_DB_USER"), dbPassword = need("HBH_DB_PASSWORD"), jwtSecret = need("HBH_JWT_SECRET"),
                publicUrl = (opt("HBH_PUBLIC_URL") ?: "http://localhost:8080").trimEnd('/'), trustProxy = opt("HBH_TRUST_PROXY") == "true",
                aiKey = opt("ANTHROPIC_API_KEY"), aiModel = if (opt("ANTHROPIC_API_KEY") != null) need("HBH_AI_MODEL") else "", aiBaseUrl = opt("HBH_AI_BASE_URL"), aiEffort = opt("HBH_AI_EFFORT") ?: "low",
                freeDaily = opt("HBH_FREE_DAILY")?.toInt() ?: 15, premiumDaily = opt("HBH_PREMIUM_DAILY")?.toInt() ?: 200,
                smtp = opt("HBH_SMTP_HOST")?.let { Smtp(it, opt("HBH_SMTP_PORT")?.toInt() ?: 587, need("HBH_SMTP_USER"), need("HBH_SMTP_PASSWORD"), need("HBH_SMTP_FROM")) },
            )
        }
    }
}
