package com.hbh.server

import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Page publique minimale : elle confirme un certificat sans révéler l'adresse ni la progression de son titulaire. */
object VerifyPage {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    fun render(p: Certificates.Public?, fr: Boolean): String {
        fun t(f: String, e: String) = if (fr) f else e
        val body = when {
            p == null -> "<p class=\"state ko\">${t("Certificat introuvable", "Certificate not found")}</p><p>${t("Aucun certificat ne porte ce numéro.", "No certificate has this number.")}</p>"
            p.revoked -> "<p class=\"state ko\">${t("Certificat révoqué", "Certificate revoked")}</p><p>${esc(p.certificate.number)}</p>"
            else -> p.certificate.run {
                val d = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(if (fr) Locale.FRENCH else Locale.ENGLISH).withZone(ZoneOffset.UTC).format(java.time.Instant.ofEpochMilli(issuedAt))
                "<p class=\"state ok\">${t("Certificat authentique", "Genuine certificate")}</p><h1>${esc(title)}</h1><p class=\"holder\">${esc(holder)}</p><dl><dt>${t("Niveau", "Level")}</dt><dd>${esc(level)}</dd><dt>${t("Délivré le", "Issued on")}</dt><dd>$d</dd><dt>${t("Numéro", "Number")}</dt><dd>${esc(number)}</dd></dl>"
            }
        }
        return "<!doctype html><html lang=\"${t("fr", "en")}\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><meta name=\"robots\" content=\"noindex\"><title>HBH English Academy</title><link rel=\"stylesheet\" href=\"/admin/style.css\"></head><body class=\"verify\"><main><img src=\"/admin/monogram.svg\" alt=\"HBH\" width=\"72\" height=\"72\"><p class=\"brand\">HBH English Academy</p>$body<p class=\"note\">${t("Attestation interne, sans équivalence avec un examen officiel (IELTS, TOEFL, Cambridge). Elle repose sur les résultats enregistrés dans l'application, sans surveillance d'examen.", "Internal certificate, not equivalent to an official examination (IELTS, TOEFL, Cambridge). It is based on results recorded in the application, without invigilation.")}</p></main></body></html>"
    }
}
