package com.hbh.server

import io.ktor.http.HttpStatusCode

class Fail(val status: HttpStatusCode, val code: String, val fr: String, val en: String) : RuntimeException(code, null, false, false)

fun invalid(fr: String, en: String): Nothing = throw Fail(HttpStatusCode.BadRequest, "invalid", fr, en)
fun unauthorized(): Nothing = throw Fail(HttpStatusCode.Unauthorized, "unauthorized", "Connexion nécessaire.", "Sign-in required.")
fun forbidden(): Nothing = throw Fail(HttpStatusCode.Forbidden, "forbidden", "Accès refusé.", "Access denied.")
fun notFound(): Nothing = throw Fail(HttpStatusCode.NotFound, "not_found", "Élément introuvable.", "Item not found.")
fun unavailable(): Nothing = throw Fail(HttpStatusCode.ServiceUnavailable, "unavailable", "Ce service n'est pas disponible pour le moment.", "This service is not available at the moment.")
