package dev.noobiegg.cyclekeep

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

internal const val painAdvice = "Severe or worsening pain needs medical advice, especially if usual pain relief has not helped. Seek urgent local medical care in that situation. Pain that persists or disrupts everyday life is worth discussing with a clinician."

@Composable
internal fun CareGuide() {
    CareCard("🌷 New to periods?") {
        Text("Start with what you notice. Log bleeding or spotting, then add pain, symptoms or a note if you want. Mark ‘Period started’ only on the first bleeding day of a new period.")
        Text("Your four optional labels are 🩸 Menstruation, 🌱 Follicular, 🌼 Ovulation and 🍃 Luteal. They are your own labels; dates alone cannot confirm ovulation. The app does not identify safe days for unprotected sex.")
        Text("Periods and patterns vary. You do not need to fill every field. Use Cycles to revisit a day, and History to find a note.")
        GuideLink("Read the NHS period guide", "https://www.nhs.uk/conditions/periods/")
    }
    CareCard("🧼 Everyday hygiene") {
        Text("Wash your hands before and after changing a menstrual product. Change pads every few hours, more often with heavier flow. Change tampons every 4–8 hours and never leave one in for more than 8 hours.")
        Text("Follow the maker’s cleaning and wearing instructions for cups, discs and reusable products. Gently wash the outside (vulva); avoid douching or scented products inside the vagina.")
        GuideLink("CDC menstrual hygiene guide", "https://www.cdc.gov/hygiene/about/menstrual-hygiene.html")
    }
    CareCard("💛 Pain deserves attention") {
        Text(painAdvice)
        Text("Endometriosis is one possible cause of persistent pelvic or period pain; there are other causes too. A score or a pattern in this app cannot diagnose it. Record how long pain lasts and how it affects you to help explain it at an appointment.")
        GuideLink("NHS guidance on period pain", "https://www.nhs.uk/symptoms/period-pain/")
    }
    CareCard("💊 Your prescribed plan") {
        Text("Oral contraceptives may be prescribed for some PCOS symptoms. Treatment depends on your needs and medical history. Use the schedule your clinician gave you; this app does not choose a medicine or dose.")
        Text("The pill checklist records what you tell it. For a missed dose, follow your medicine leaflet or ask a pharmacist or clinician; do not use this checklist to decide whether to take an extra dose.")
        GuideLink("FDA information about PCOS", "https://www.fda.gov/consumers/womens-health-topics/polycystic-ovary-syndrome-pcos")
    }
    CareCard("🩺 Before an appointment") {
        Text("Note your questions, recent period dates, pain duration, medicines and how symptoms affect daily life. History’s pain filter can help you find relevant days. Bring a readable CSV if you want to share your daily records.")
        Text("Appointments here are personal notes, not bookings. Contact your clinic to arrange or change a visit. There are no background alerts in this version.")
    }
    Text("Guidance reviewed 4 December 2026. Links open in your browser; the guides above remain available offline.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun GuideLink(title: String, url: String) {
    val handler = LocalUriHandler.current
    TextButton(onClick = { handler.openUri(url) }, modifier = Modifier.fillMaxWidth()) { Text(title) }
}
