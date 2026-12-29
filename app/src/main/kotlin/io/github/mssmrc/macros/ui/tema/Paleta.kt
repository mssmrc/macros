package io.github.mssmrc.macros.ui.tema

import androidx.compose.ui.graphics.Color

/**
 * Cores que o usuario pode escolher. Para criar uma paleta nova, inclua uma linha aqui:
 * a tela Aparência e o tema claro e escuro se ajustam sozinhos.
 */
enum class Paleta(val id: String, val nome: String, val forte: Color, val escura: Color, val destaque: Color, val profunda: Color) {
    BETERRABA("beterraba", "Beterraba", Color(0xFF8A1650), Color(0xFF5C0D35), Color(0xFFFFC83D), Color(0xFF37081F)),
    ABACATE("abacate", "Abacate", Color(0xFF2F5F1F), Color(0xFF1F4114), Color(0xFFCFE45C), Color(0xFF16290D)),
    MIRTILO("mirtilo", "Mirtilo", Color(0xFF2C3C96), Color(0xFF1C2768), Color(0xFF8FD8FF), Color(0xFF0D1440)),
    GOIABA("goiaba", "Goiaba", Color(0xFFB8323A), Color(0xFF7A1C24), Color(0xFFFFB59E), Color(0xFF3D0A0F)),
    CAFE("cafe", "Café", Color(0xFF51301F), Color(0xFF371F13), Color(0xFFFFB45E), Color(0xFF2B150A)),
    GRAFITE("grafite", "Grafite", Color(0xFF2B2B31), Color(0xFF202025), Color(0xFFE3E3E8), Color(0xFF18181C));

    companion object {
        fun porId(id: String) = entries.firstOrNull { it.id == id } ?: BETERRABA
    }
}
