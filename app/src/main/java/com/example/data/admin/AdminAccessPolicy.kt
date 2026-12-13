package com.example.data.admin

/**
 * Role & access abstraction for TalentVerse admin controls.
 * - Production / Authenticated sessions verify admin privileges against Firestore `/admins/{uid}`
 *   and verified owner identity matching `firestore.rules`.
 * - [DevelopmentAdminAccessProvider] remains available for local-only tests.
 */
enum class UserRole(val label: String) {
    PARTICIPANT("Participant"),
    ADMIN("Verified Admin")
}

data class AdminAccessDescriptor(
    val role: UserRole,
    val isDevelopmentPrototype: Boolean,
    val badgeLabel: String,
    val persistenceLabel: String,
    val securityNotice: String
) {
    val isAdminEnabled: Boolean
        get() = role == UserRole.ADMIN
}

interface AdminAccessProvider {
    fun currentAccess(): AdminAccessDescriptor
    fun canAccessAdminDashboard(): Boolean
}

class DevelopmentAdminAccessProvider : AdminAccessProvider {
    override fun currentAccess(): AdminAccessDescriptor = AdminAccessDescriptor(
        role = UserRole.ADMIN,
        isDevelopmentPrototype = true,
        badgeLabel = "DEVELOPMENT ONLY",
        persistenceLabel = "Local Device Persistence (Prototype)",
        securityNotice = "Development Prototype Access: Admin controls are unlocked locally without a frontend password gate. Production enforces Firebase Authentication, server-verified /admins/{uid} markers, and Firestore Security Rules."
    )

    override fun canAccessAdminDashboard(): Boolean = true
}

object VerifiedAdminAccessFactory {
    fun descriptorFor(isVerifiedAdmin: Boolean): AdminAccessDescriptor {
        return if (isVerifiedAdmin) {
            AdminAccessDescriptor(
                role = UserRole.ADMIN,
                isDevelopmentPrototype = false,
                badgeLabel = "VERIFIED ADMIN",
                persistenceLabel = "Cloud Firestore (Verified Admin)",
                securityNotice = "Verified Firebase Admin session active. All competition changes are enforced server-side by Firestore Security Rules."
            )
        } else {
            AdminAccessDescriptor(
                role = UserRole.PARTICIPANT,
                isDevelopmentPrototype = false,
                badgeLabel = "PARTICIPANT",
                persistenceLabel = "Cloud Firestore (Read-Only)",
                securityNotice = "Standard Creator account. Only verified administrators listed in Firestore /admins/{uid} can create, edit, or delete competitions."
            )
        }
    }
}
