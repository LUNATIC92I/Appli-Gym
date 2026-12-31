package com.alquran.app.ui

import com.alquran.app.R

// Fichier généré par outils/illustrations/dessins.py
fun illustration(name: String): Int = when (name) {
    "f_books" -> R.drawable.guide_f_books
    "f_lamps" -> R.drawable.guide_f_lamps
    "f_light" -> R.drawable.guide_f_light
    "f_pen" -> R.drawable.guide_f_pen
    "f_scale" -> R.drawable.guide_f_scale
    "f_wings" -> R.drawable.guide_f_wings
    "g_body" -> R.drawable.guide_g_body
    "g_calendar" -> R.drawable.guide_g_calendar
    "g_check" -> R.drawable.guide_g_check
    "g_head" -> R.drawable.guide_g_head
    "g_list" -> R.drawable.guide_g_list
    "g_wash" -> R.drawable.guide_g_wash
    "g_water" -> R.drawable.guide_g_water
    "g_when" -> R.drawable.guide_g_when
    "h_arafat" -> R.drawable.guide_h_arafat
    "h_bag" -> R.drawable.guide_h_bag
    "h_check" -> R.drawable.guide_h_check
    "h_forbidden" -> R.drawable.guide_h_forbidden
    "h_hair" -> R.drawable.guide_h_hair
    "h_home" -> R.drawable.guide_h_home
    "h_ihram" -> R.drawable.guide_h_ihram
    "h_jamarat" -> R.drawable.guide_h_jamarat
    "h_maqam" -> R.drawable.guide_h_maqam
    "h_mina" -> R.drawable.guide_h_mina
    "h_miqat" -> R.drawable.guide_h_miqat
    "h_mosque" -> R.drawable.guide_h_mosque
    "h_muzdalifa" -> R.drawable.guide_h_muzdalifa
    "h_road" -> R.drawable.guide_h_road
    "h_sacrifice" -> R.drawable.guide_h_sacrifice
    "h_sai" -> R.drawable.guide_h_sai
    "h_talbiya" -> R.drawable.guide_h_talbiya
    "h_tawaf" -> R.drawable.guide_h_tawaf
    "h_types" -> R.drawable.guide_h_types
    "j_absent" -> R.drawable.guide_j_absent
    "j_burial" -> R.drawable.guide_j_burial
    "j_check" -> R.drawable.guide_j_check
    "j_child" -> R.drawable.guide_j_child
    "j_imam" -> R.drawable.guide_j_imam
    "j_late" -> R.drawable.guide_j_late
    "j_rows" -> R.drawable.guide_j_rows
    "j_salam" -> R.drawable.guide_j_salam
    "j_t1" -> R.drawable.guide_j_t1
    "j_t2" -> R.drawable.guide_j_t2
    "j_t3" -> R.drawable.guide_j_t3
    "j_t4" -> R.drawable.guide_j_t4
    "m_camphor" -> R.drawable.guide_m_camphor
    "m_cover" -> R.drawable.guide_m_cover
    "m_dignity" -> R.drawable.guide_m_dignity
    "m_people" -> R.drawable.guide_m_people
    "m_shroud" -> R.drawable.guide_m_shroud
    "m_table" -> R.drawable.guide_m_table
    "m_towel" -> R.drawable.guide_m_towel
    "m_wash" -> R.drawable.guide_m_wash
    "m_water" -> R.drawable.guide_m_water
    "m_wrap" -> R.drawable.guide_m_wrap
    "p_fast" -> R.drawable.guide_p_fast
    "p_prayer" -> R.drawable.guide_p_prayer
    "p_shahada" -> R.drawable.guide_p_shahada
    "t_earth" -> R.drawable.guide_t_earth
    "w_arms" -> R.drawable.guide_w_arms
    "w_bismillah" -> R.drawable.guide_w_bismillah
    "w_cancel" -> R.drawable.guide_w_cancel
    "w_check" -> R.drawable.guide_w_check
    "w_dua" -> R.drawable.guide_w_dua
    "w_ears" -> R.drawable.guide_w_ears
    "w_face" -> R.drawable.guide_w_face
    "w_feet" -> R.drawable.guide_w_feet
    "w_hands" -> R.drawable.guide_w_hands
    "w_head" -> R.drawable.guide_w_head
    "w_heart" -> R.drawable.guide_w_heart
    "w_mouth" -> R.drawable.guide_w_mouth
    "w_nose" -> R.drawable.guide_w_nose
    "w_ok" -> R.drawable.guide_w_ok
    "w_order" -> R.drawable.guide_w_order
    "w_water" -> R.drawable.guide_w_water
    "z_bank" -> R.drawable.guide_z_bank
    "z_debt" -> R.drawable.guide_z_debt
    "z_fitr" -> R.drawable.guide_z_fitr
    "z_give" -> R.drawable.guide_z_give
    "z_gold" -> R.drawable.guide_z_gold
    "z_goods" -> R.drawable.guide_z_goods
    "z_hawl" -> R.drawable.guide_z_hawl
    "z_invest" -> R.drawable.guide_z_invest
    "z_list" -> R.drawable.guide_z_list
    "z_people" -> R.drawable.guide_z_people
    "z_person" -> R.drawable.guide_z_person
    "z_scale" -> R.drawable.guide_z_scale
    "z_two" -> R.drawable.guide_z_two
    else -> error("Illustration inconnue : $name")
}

fun guideIcon(name: String): Int = when (name) {
    "ghusl" -> R.drawable.ic_g_ghusl
    "kaaba" -> R.drawable.ic_g_kaaba
    "light" -> R.drawable.ic_g_light
    "pillars" -> R.drawable.ic_g_pillars
    "rows" -> R.drawable.ic_g_rows
    "sai" -> R.drawable.ic_g_sai
    "scale" -> R.drawable.ic_g_scale
    "shroud" -> R.drawable.ic_g_shroud
    "wudu" -> R.drawable.ic_g_wudu
    else -> R.drawable.ic_auto_stories
}
