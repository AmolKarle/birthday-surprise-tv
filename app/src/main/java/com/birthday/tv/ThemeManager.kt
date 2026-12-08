package com.birthday.tv

import android.graphics.Color

data class CelebrationTheme(

    val id: String,
    val name: String,
    val background: Int,
    val gradient: Int,
    val primary: Int,
    val secondary: Int,
    val text: Int,
    val particle: String
)

object ThemeManager {

    private fun color(value: String): Int {
        return Color.parseColor(value)
    }

    val themes = listOf(

        CelebrationTheme(
            "romantic_hearts",
            "Romantic Hearts",
            color("#291521"),
            color("#641F3D"),
            color("#E9C98B"),
            color("#D89BAA"),
            color("#FFF5EA"),
            "heart"
        ),

        CelebrationTheme(
            "royal_golden",
            "Royal Golden",
            color("#100C08"),
            color("#493519"),
            color("#FFD700"),
            color("#E9C98B"),
            color("#FFF8E7"),
            "gold"
        ),

        CelebrationTheme(
            "birthday_party",
            "Birthday Party",
            color("#21113D"),
            color("#663399"),
            color("#FFDA86"),
            color("#FF79B0"),
            color("#FFFFFF"),
            "confetti"
        ),

        CelebrationTheme(
            "dreamy_night",
            "Dreamy Night",
            color("#080D21"),
            color("#253C78"),
            color("#C2C9FF"),
            color("#88B8FF"),
            color("#FFFFFF"),
            "star"
        ),

        CelebrationTheme(
            "rose_garden",
            "Rose Garden",
            color("#291019"),
            color("#782B49"),
            color("#FFC4D5"),
            color("#E86B91"),
            color("#FFF5EA"),
            "petal"
        ),

        CelebrationTheme(
            "beautiful_memories",
            "Beautiful Memories",
            color("#B89A7B"),
            color("#E9D8C2"),
            color("#694635"),
            color("#A36C53"),
            color("#38251C"),
            "heart"
        )
    )

    fun getTheme(id: String): CelebrationTheme {

        if (id == "mixed") {
            return themes.random()
        }

        return themes.firstOrNull {
            it.id == id
        } ?: themes.first()
    }

    fun getNextTheme(
        current: CelebrationTheme
    ): CelebrationTheme {

        return themes.filter {
            it.id != current.id
        }.random()
    }
}
