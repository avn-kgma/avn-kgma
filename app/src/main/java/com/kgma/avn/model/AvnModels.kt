package com.kgma.avn.model

import kotlinx.serialization.Serializable

@Serializable
data class SavedAccount(
    val studentId: String,
    val password: String,
    val displayName: String = ""
)

@Serializable
data class StudentProfile(
    val fio: String = "",
    val gender: String = "",
    val birthDate: String = "",
    val nationality: String = "",
    val citizenship: String = "",
    val inn: String = "",
    val phone: String = "",
    val email: String = "",
    val photoBase64: String = ""
)

@Serializable
data class StudentGroup(
    val idGroup: Int,
    val nameGroup: String,
    val rate: Int
)

@Serializable
data class ScoreEntry(
    val year: String,
    val semester: String,
    val discipline: String,
    val credits: Double,
    val examType: String,
    val hours: Int,
    val letterGrade: String,
    val gpaPoints: Double,
    val scorePercent: Double,
    val qualityPoints: Double
)

@Serializable
data class PaymentContract(
    val idRate: Int,
    val year: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val debtAmount: Double,
    val speciality: String
)

@Serializable
data class StudentOrder(
    val groupName: String,
    val idRate: Int,
    val action: String,
    val date: String,
    val semester: String,
    val speciality: String,
    val years: String,
    val faculty: String
)

@Serializable
data class NewsItem(
    val id: String,
    val message: String,
    val author: String
)

@Serializable
data class AvnDashboardData(
    val profile: StudentProfile = StudentProfile(),
    val groups: List<StudentGroup> = emptyList(),
    val scores: List<ScoreEntry> = emptyList(),
    val contracts: List<PaymentContract> = emptyList(),
    val orders: List<StudentOrder> = emptyList(),
    val news: List<NewsItem> = emptyList(),
    val lastUpdatedMillis: Long = 0L
) {
    val totalCredits: Double
        get() = scores.sumOf { it.credits }

    val overallGpa: Double
        get() {
            val valid = scores.filter { it.credits > 0 && it.gpaPoints > 0 }
            val creds = valid.sumOf { it.credits }
            return if (creds > 0) valid.sumOf { it.gpaPoints * it.credits } / creds else 0.0
        }

    val totalDebt: Double
        get() = contracts.sumOf { it.debtAmount }
}

@Serializable
data class MarkNotification(
    val id: String,
    val subjectId: Int,
    val subjectName: String,
    val lessonTypeId: Int,
    val lessonType: String,
    val teacherId: Int,
    val teacher: String,
    val visitDate: String,
    val oldMark: String,
    val newMark: String,
    val scoreBall: Double = 0.0,
    val isRework: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

@Serializable
data class WidgetMarkItem(
    val subject: String,
    val visitDate: String,
    val otsenka: String,
    val scoreBall: Double = 0.0,
    val lessonType: String = ""
)
