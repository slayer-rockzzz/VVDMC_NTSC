package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.content.SharedPreferences
import com.uom.vvdmc.ntsc.data.model.LetterHeadConfig

object LetterHeadPreferences {

    private const val PREF_NAME = "vvdc_letter_head_prefs"

    private const val KEY_REF_NO = "key_ref_no"
    private const val KEY_OUTWARD_DATE = "key_outward_date"
    private const val KEY_ADDRESSEE = "key_addressee"
    private const val KEY_SUBJECT = "key_subject"
    private const val KEY_PARA1 = "key_para1"
    private const val KEY_PARA2 = "key_para2"
    private const val KEY_SIGNATORY_NAME = "key_signatory_name"
    private const val KEY_SIGNATORY_DESIG = "key_signatory_desig"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun getConfig(context: Context): LetterHeadConfig {
        val prefs = getPrefs(context)
        return LetterHeadConfig(
            referenceNo = prefs.getString(KEY_REF_NO, LetterHeadConfig.DEFAULT_REF_NO) ?: LetterHeadConfig.DEFAULT_REF_NO,
            outwardDate = prefs.getString(KEY_OUTWARD_DATE, "") ?: "",
            addressee = prefs.getString(KEY_ADDRESSEE, LetterHeadConfig.DEFAULT_ADDRESSEE) ?: LetterHeadConfig.DEFAULT_ADDRESSEE,
            subjectTemplate = prefs.getString(KEY_SUBJECT, LetterHeadConfig.DEFAULT_SUBJECT) ?: LetterHeadConfig.DEFAULT_SUBJECT,
            paragraph1 = prefs.getString(KEY_PARA1, LetterHeadConfig.DEFAULT_PARA1) ?: LetterHeadConfig.DEFAULT_PARA1,
            paragraph2Template = prefs.getString(KEY_PARA2, LetterHeadConfig.DEFAULT_PARA2) ?: LetterHeadConfig.DEFAULT_PARA2,
            signatoryName = prefs.getString(KEY_SIGNATORY_NAME, LetterHeadConfig.DEFAULT_SIGNATORY_NAME) ?: LetterHeadConfig.DEFAULT_SIGNATORY_NAME,
            signatoryDesignation = prefs.getString(KEY_SIGNATORY_DESIG, LetterHeadConfig.DEFAULT_SIGNATORY_DESIG) ?: LetterHeadConfig.DEFAULT_SIGNATORY_DESIG
        )
    }

    fun saveConfig(context: Context, config: LetterHeadConfig) {
        getPrefs(context).edit().apply {
            putString(KEY_REF_NO, config.referenceNo)
            putString(KEY_OUTWARD_DATE, config.outwardDate)
            putString(KEY_ADDRESSEE, config.addressee)
            putString(KEY_SUBJECT, config.subjectTemplate)
            putString(KEY_PARA1, config.paragraph1)
            putString(KEY_PARA2, config.paragraph2Template)
            putString(KEY_SIGNATORY_NAME, config.signatoryName)
            putString(KEY_SIGNATORY_DESIG, config.signatoryDesignation)
            apply()
        }
    }

    fun resetToDefaults(context: Context): LetterHeadConfig {
        getPrefs(context).edit().clear().apply()
        return LetterHeadConfig()
    }
}
