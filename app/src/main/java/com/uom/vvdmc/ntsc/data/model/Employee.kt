package com.uom.vvdmc.ntsc.data.model

data class Employee(
    val id: Long = 0,
    val name: String,
    val designation: String,
    val bankAccountNo: String = "",
    val ifscCode: String = "",
    val perDayRate: Double = 600.0,
    val displayOrder: Int = 0,
    val gender: String = "",
    val customMarathiName: String = "",
    val password: String = "",
    val profilePhotoBase64: String = "",
    val isActive: Boolean = true
) {
    val resolvedGender: String
        get() {
            if (gender.isNotBlank()) return gender
            val n = name.lowercase()
            return when {
                n.contains("mrs") || n.contains("ms.") || n.contains("miss") || n.contains("smt") ||
                n.contains("female") || n.contains("nimisha") || n.contains("prachi") || n.contains("vaidehi") -> "Female"
                else -> "Male"
            }
        }

    val cleanName: String
        get() {
            return name
                .replace(Regex("^(Mr\\.|Mrs\\.|Ms\\.|Miss|Smt\\.|Shri)\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
        }

    val marathiName: String
        get() {
            if (customMarathiName.isNotBlank()) return customMarathiName
            return defaultMarathiNameFor(name)
        }

    val marathiDesignation: String
        get() {
            val d = designation.lowercase()
            return when {
                d.contains("clerk") || d.contains("ty.") -> "टंकलिपिक"
                d.contains("lab") || d.contains("assistant") || d.contains("it") -> "संगणक प्रयोगशाळा सहाय्यक"
                d.contains("librarian") || d.contains("library") -> "ग्रंथपाल"
                d.contains("shipai") || d.contains("hamal") || d.contains("peon") -> "शिपाई -कम -हमाल"
                else -> designation
            }
        }

    companion object {
        fun defaultMarathiNameFor(name: String): String {
            val n = name.lowercase()
            return when {
                n.contains("prasad") -> "श्री.प्रसाद रमेश धुरे"
                n.contains("nimisha") -> "कु.निमिषा नितीन तळेकर"
                n.contains("prachi") -> "श्रीमती.प्राची प्रवीण मुणगेकर"
                n.contains("pujari") || n.contains("jeevan") || n.contains("jivan") -> "श्री.जीवन गंगाराम पुजारी"
                n.contains("minesh") -> "श्री.मिनेश बळवंत तळेकर"
                n.contains("chindarkar") || n.contains("ganesh") -> "श्री.गणेश सत्यविजय चिंदरकर"
                n.contains("vaidehi") || n.contains("patil") -> "श्रीमती. वैदेही विजय पाटील"
                else -> name
            }
        }
    }
}
