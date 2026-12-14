package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Formas para el tema claro "Claro Profesional": radios suaves y orgánicos.
 */
val LightElectroShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),      // Campos, filas, chips cuadrados, íconos sección
    medium = RoundedCornerShape(16.dp),     // Botones principales
    large = RoundedCornerShape(22.dp),      // Tarjetas
    extraLarge = RoundedCornerShape(32.dp)  // Logo de bienvenida / hojas
)

/**
 * Formas para el tema oscuro "Industrial Voltaje": esquinas rectas y técnicas.
 */
val DarkElectroShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),       // Íconos de sección
    medium = RoundedCornerShape(8.dp),      // Botones, campos, filas, chips
    large = RoundedCornerShape(10.dp),      // Tarjetas
    extraLarge = RoundedCornerShape(14.dp)  // Logo de bienvenida / diálogos
)
