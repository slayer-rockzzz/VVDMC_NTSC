package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.content.SharedPreferences
import com.uom.vvdmc.ntsc.data.model.CollegeProfile

object CollegeProfileManager {
    private const val PREFS_NAME = "college_profile_prefs"
    private const val KEY_COLLEGE_NAME = "key_college_name"
    private const val KEY_COLLEGE_CODE = "key_college_code"
    private const val KEY_DEPARTMENT = "key_department"
    private const val KEY_PREPARED_BY = "key_prepared_by"
    private const val KEY_VERIFIED_BY = "key_verified_by"
    private const val KEY_APPROVED_BY = "key_approved_by"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getProfile(context: Context): CollegeProfile {
        val prefs = getPrefs(context)
        val defaultProfile = CollegeProfile()
        val savedName = prefs.getString(KEY_COLLEGE_NAME, defaultProfile.collegeName) ?: defaultProfile.collegeName
        val collegeName = if (savedName == "NON TEACHING STAFF CHANGES" || savedName.isBlank()) {
            defaultProfile.collegeName
        } else {
            savedName
        }
        return CollegeProfile(
            collegeName = collegeName,
            collegeCode = prefs.getString(KEY_COLLEGE_CODE, defaultProfile.collegeCode) ?: defaultProfile.collegeCode,
            department = prefs.getString(KEY_DEPARTMENT, defaultProfile.department) ?: defaultProfile.department,
            preparedByTitle = prefs.getString(KEY_PREPARED_BY, defaultProfile.preparedByTitle) ?: defaultProfile.preparedByTitle,
            verifiedByTitle = prefs.getString(KEY_VERIFIED_BY, defaultProfile.verifiedByTitle) ?: defaultProfile.verifiedByTitle,
            approvedByTitle = prefs.getString(KEY_APPROVED_BY, defaultProfile.approvedByTitle) ?: defaultProfile.approvedByTitle
        )
    }

    fun saveProfile(context: Context, profile: CollegeProfile) {
        getPrefs(context).edit()
            .putString(KEY_COLLEGE_NAME, profile.collegeName)
            .putString(KEY_COLLEGE_CODE, profile.collegeCode)
            .putString(KEY_DEPARTMENT, profile.department)
            .putString(KEY_PREPARED_BY, profile.preparedByTitle)
            .putString(KEY_VERIFIED_BY, profile.verifiedByTitle)
            .putString(KEY_APPROVED_BY, profile.approvedByTitle)
            .apply()
    }
}
