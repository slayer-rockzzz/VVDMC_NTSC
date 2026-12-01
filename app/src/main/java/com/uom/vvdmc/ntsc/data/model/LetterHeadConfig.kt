package com.uom.vvdmc.ntsc.data.model

data class LetterHeadConfig(
    val referenceNo: String = DEFAULT_REF_NO,
    val outwardDate: String = "",
    val addressee: String = DEFAULT_ADDRESSEE,
    val subjectTemplate: String = DEFAULT_SUBJECT,
    val paragraph1: String = DEFAULT_PARA1,
    val paragraph2Template: String = DEFAULT_PARA2,
    val signatoryName: String = DEFAULT_SIGNATORY_NAME,
    val signatoryDesignation: String = DEFAULT_SIGNATORY_DESIG
) {
    companion object {
        const val DEFAULT_REF_NO = "No.VVDC/2026-27/"

        const val DEFAULT_ADDRESSEE = "प्रति,\nमा. सहाय्यक कुलसचिव,\nवेतन विभाग,\nवित्त व लेखा विभाग,\nमुंबई विद्यापीठ, फोर्ट,\nमुंबई - ४०० ०३२"

        const val DEFAULT_SUBJECT = "विषय :   {DATES_MARATHI}  दरम्यान कार्यालयीन कामकाजाकरीता नियुक्त केलेल्या कर्मचाऱ्यांचे साप्ताहिक वेतन अदा करणेबाबत."

        const val DEFAULT_PARA1 = "उपरोक्त विषयान्वये, मानव संसाधन विकास कक्ष - १ पत्र क्र. ईएसटी/आयसीडी/२०२२-२३/२१५५/दि.१७/१२/२०२२, मासंविक-१/आयसीडी/२०२३-२४/२५२८५/दि.१५/०२/२०२४, पत्र क्र. मासंविक-१/आयसीडी/२०२४-२५/३३७/दि.०५/०७/२०२४ आणि क्र. मसंविक-१/आयसीडी/२०२४-२५/११७३/दि. ०७/०३/२०२५ आमच्या विभागात खालील कर्मचाऱ्यांची नेमणूक करण्यात आलेली आहे."

        const val DEFAULT_PARA2 = "मुंबई विद्यापीठाचे परिपत्रक क्र. मासंवीक/आयसीडी/२०२६-२७/५८५७०. दिनांक – २९ जुलै २०२६ (सौर, ७ श्रावण, शके १९४८) नुसार, दिनांक १ ऑगस्ट २०२६ पासून विद्यापीठात कार्यरत रोजंदारी तत्वावर नियुक्त केलेल्या कर्मचाऱ्यांचे प्रतिदिन वेतन रु. ६००/- प्रमाणे आहे. त्यानुसार दि. {START_DATE} ते दि. {END_DATE} रोजीचे एकूण रुपये {TOTAL_AMOUNT}/- ({AMOUNT_IN_WORDS}) सर्वसाधरण निधीतून (शिक्षकेतर कर्मचारी) अदा करण्यास पाठवित आहोत. त्याचा तपशील खालील प्रमाणे आहे."

        const val DEFAULT_SIGNATORY_NAME = "श्रीपाद वेलिंग"
        const val DEFAULT_SIGNATORY_DESIG = "प्र. संचालक\nसिंधुदुर्ग उप-परिसर"
    }
}
