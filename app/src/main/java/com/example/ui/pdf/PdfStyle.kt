package com.example.ui.pdf

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

enum class PdfTemplate(val title: String, val subtitle: String) {
    CLASSIC("Clásico", "Encabezado formal con marco completo y tablas tradicionales"),
    MODERN("Moderno", "Bandas de acento limpias, tipografía moderna y tarjetas resumen"),
    MINIMAL("Minimalista", "Líneas finas, máximo espacio en blanco y estética sobria"),
    TECHNICAL("Técnico", "Estilo plano azul / ingeniería con cajetín normado y retícula");

    companion object {
        fun fromName(name: String?): PdfTemplate =
            entries.firstOrNull { it.name == name } ?: MODERN
    }
}

enum class PdfPageSize(val title: String, val widthPt: Int, val heightPt: Int) {
    LETTER("Carta (8.5×11\")", 612, 792),
    LEGAL("Oficio (8.5×14\")", 612, 1008),
    A4("A4 (210×297 mm)", 595, 842),
    TABLOID("Doble carta (11×17\")", 792, 1224);

    companion object {
        fun fromName(name: String?): PdfPageSize =
            entries.firstOrNull { it.name == name } ?: LETTER
    }
}

enum class PdfOrientation(val title: String) {
    PORTRAIT("Vertical"),
    LANDSCAPE("Horizontal");

    companion object {
        fun fromName(name: String?): PdfOrientation =
            entries.firstOrNull { it.name == name } ?: LANDSCAPE
    }
}

enum class PdfMargins(val title: String, val points: Float) {
    NARROW("Estrecho (18 pt)", 18f),
    NORMAL("Normal (30 pt)", 30f),
    WIDE("Amplio (44 pt)", 44f);

    companion object {
        fun fromName(name: String?): PdfMargins =
            entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

data class PdfColorPalette(
    val id: String,
    val name: String,
    val primaryHex: String,
    val secondaryHex: String,
    val surfaceHex: String,
    val borderHex: String
) {
    val primaryInt: Int get() = parseHexColor(primaryHex, 0xFF0E7490.toInt())
    val secondaryInt: Int get() = parseHexColor(secondaryHex, 0xFF22D3EE.toInt())
    val surfaceInt: Int get() = parseHexColor(surfaceHex, 0xFFF1F5F9.toInt())
    val borderInt: Int get() = parseHexColor(borderHex, 0xFFCBD5E1.toInt())

    val primaryCompose: Color get() = Color(primaryInt)
    val secondaryCompose: Color get() = Color(secondaryInt)

    companion object {
        val presets: List<PdfColorPalette> = listOf(
            PdfColorPalette("ELECTRIC_BLUE", "Azul eléctrico", "#0B4F8A", "#22D3EE", "#EFF6FF", "#BFDBFE"),
            PdfColorPalette("AMBER", "Ámbar", "#B45309", "#F59E0B", "#FFFBEB", "#FDE68A"),
            PdfColorPalette("GREEN", "Verde", "#047857", "#34D399", "#ECFDF5", "#A7F3D0"),
            PdfColorPalette("GRAPHITE", "Grafito", "#1E293B", "#64748B", "#F8FAFC", "#CBD5E1"),
            PdfColorPalette("RED", "Rojo", "#B91C1C", "#F87171", "#FEF2F2", "#FECACA"),
            PdfColorPalette("VIOLET", "Violeta", "#6D28D9", "#A78BFA", "#F5F3FF", "#DDD6FE")
        )

        fun byId(id: String, customPrimaryHex: String = "#0B4F8A", customSecondaryHex: String = "#22D3EE"): PdfColorPalette {
            if (id == "CUSTOM") {
                return PdfColorPalette(
                    id = "CUSTOM",
                    name = "Personalizada",
                    primaryHex = customPrimaryHex,
                    secondaryHex = customSecondaryHex,
                    surfaceHex = "#F8FAFC",
                    borderHex = "#CBD5E1"
                )
            }
            return presets.firstOrNull { it.id == id } ?: presets.first()
        }

        fun parseHexColor(hex: String, fallback: Int): Int {
            return try {
                val clean = if (hex.startsWith("#")) hex else "#$hex"
                AndroidColor.parseColor(clean)
            } catch (_: Exception) {
                fallback
            }
        }
    }
}

data class CreatorProfile(
    val fullName: String = "",
    val title: String = "Ing. Electricista",
    val company: String = "",
    val phone: String = "",
    val email: String = "",
    val licenseNumber: String = "",
    val logoPath: String = "",
    val signaturePath: String = "",
    val onboardingCompleted: Boolean = false
) {
    val displayName: String get() = fullName.ifBlank { "Profesional Eléctrico" }
    val contactSummary: String
        get() = listOf(phone, email).filter { it.isNotBlank() }.joinToString(" · ")
}

data class PdfStyle(
    val template: PdfTemplate = PdfTemplate.MODERN,
    val paletteId: String = "ELECTRIC_BLUE",
    val customPrimaryHex: String = "#0B4F8A",
    val customSecondaryHex: String = "#22D3EE",
    val pageSize: PdfPageSize = PdfPageSize.LETTER,
    val orientation: PdfOrientation = PdfOrientation.LANDSCAPE,
    val margins: PdfMargins = PdfMargins.NORMAL,
    val creatorName: String = "",
    val creatorTitle: String = "",
    val creatorCompany: String = "",
    val creatorContact: String = "",
    val creatorLicense: String = "",
    val creatorLogoPath: String = "",
    val creatorSignaturePath: String = ""
) {
    val resolvedPalette: PdfColorPalette
        get() = PdfColorPalette.byId(paletteId, customPrimaryHex, customSecondaryHex)

    val resolvedPageWidth: Int
        get() = if (orientation == PdfOrientation.LANDSCAPE) {
            maxOf(pageSize.widthPt, pageSize.heightPt)
        } else {
            minOf(pageSize.widthPt, pageSize.heightPt)
        }

    val resolvedPageHeight: Int
        get() = if (orientation == PdfOrientation.LANDSCAPE) {
            minOf(pageSize.widthPt, pageSize.heightPt)
        } else {
            maxOf(pageSize.widthPt, pageSize.heightPt)
        }

    fun withCreatorFallback(profile: CreatorProfile): PdfStyle = copy(
        creatorName = creatorName.ifBlank { profile.fullName },
        creatorTitle = creatorTitle.ifBlank { profile.title },
        creatorCompany = creatorCompany.ifBlank { profile.company },
        creatorContact = creatorContact.ifBlank { profile.contactSummary },
        creatorLicense = creatorLicense.ifBlank { profile.licenseNumber },
        creatorLogoPath = creatorLogoPath.ifBlank { profile.logoPath },
        creatorSignaturePath = creatorSignaturePath.ifBlank { profile.signaturePath }
    )

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("template", template.name)
        obj.put("paletteId", paletteId)
        obj.put("customPrimaryHex", customPrimaryHex)
        obj.put("customSecondaryHex", customSecondaryHex)
        obj.put("pageSize", pageSize.name)
        obj.put("orientation", orientation.name)
        obj.put("margins", margins.name)
        obj.put("creatorName", creatorName)
        obj.put("creatorTitle", creatorTitle)
        obj.put("creatorCompany", creatorCompany)
        obj.put("creatorContact", creatorContact)
        obj.put("creatorLicense", creatorLicense)
        obj.put("creatorLogoPath", creatorLogoPath)
        obj.put("creatorSignaturePath", creatorSignaturePath)
        return obj.toString()
    }

    companion object {
        fun fromJson(json: String?, fallback: PdfStyle = PdfStyle()): PdfStyle {
            if (json.isNullOrBlank()) return fallback
            return try {
                val obj = JSONObject(json)
                PdfStyle(
                    template = PdfTemplate.fromName(obj.optString("template", fallback.template.name)),
                    paletteId = obj.optString("paletteId", fallback.paletteId).ifBlank { fallback.paletteId },
                    customPrimaryHex = obj.optString("customPrimaryHex", fallback.customPrimaryHex).ifBlank { fallback.customPrimaryHex },
                    customSecondaryHex = obj.optString("customSecondaryHex", fallback.customSecondaryHex).ifBlank { fallback.customSecondaryHex },
                    pageSize = PdfPageSize.fromName(obj.optString("pageSize", fallback.pageSize.name)),
                    orientation = PdfOrientation.fromName(obj.optString("orientation", fallback.orientation.name)),
                    margins = PdfMargins.fromName(obj.optString("margins", fallback.margins.name)),
                    creatorName = obj.optString("creatorName", fallback.creatorName),
                    creatorTitle = obj.optString("creatorTitle", fallback.creatorTitle),
                    creatorCompany = obj.optString("creatorCompany", fallback.creatorCompany),
                    creatorContact = obj.optString("creatorContact", fallback.creatorContact),
                    creatorLicense = obj.optString("creatorLicense", fallback.creatorLicense),
                    creatorLogoPath = obj.optString("creatorLogoPath", fallback.creatorLogoPath),
                    creatorSignaturePath = obj.optString("creatorSignaturePath", fallback.creatorSignaturePath)
                )
            } catch (_: Exception) {
                fallback
            }
        }
    }
}
