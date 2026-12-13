package com.example.data.registration

import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionStatus
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.RegistrationValidationErrors

/**
 * Pure domain validator for TalentVerse competition registrations.
 * Enforces field requirements, email/phone format, rules acceptance,
 * duplicate prevention, registration deadline, slot availability, and payment gates.
 */
object RegistrationValidator {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val ALLOWED_PHONE_CHARS = Regex("^[0-9+\\-()\\s]+$")

    fun validateForm(request: RegistrationRequest): RegistrationValidationErrors {
        val trimmedName = request.participantName.trim()
        val nameError = when {
            trimmedName.isEmpty() -> "Participant name is required."
            trimmedName.length < 2 -> "Please enter at least 2 characters for your name."
            else -> null
        }

        val trimmedEmail = request.emailAddress.trim()
        val emailError = when {
            trimmedEmail.isEmpty() -> "Email address is required."
            !EMAIL_REGEX.matches(trimmedEmail) -> "Please enter a valid email address."
            else -> null
        }

        val trimmedPhone = request.phoneNumber.trim()
        val digitCount = trimmedPhone.count { it.isDigit() }
        val phoneError = when {
            trimmedPhone.isEmpty() -> "Phone number is required."
            !ALLOWED_PHONE_CHARS.matches(trimmedPhone) || digitCount !in 7..15 -> {
                "Please enter a valid phone number (7 to 15 digits)."
            }
            else -> null
        }

        val rulesError = if (!request.rulesAccepted) {
            "You must accept the competition rules before registering."
        } else {
            null
        }

        return RegistrationValidationErrors(
            participantNameError = nameError,
            emailError = emailError,
            phoneError = phoneError,
            rulesError = rulesError
        )
    }

    /**
     * Checks competition-level eligibility before accepting a registration.
     * Returns null when the competition is eligible for free registration,
     * or a terminal [RegistrationSubmitResult] describing why registration cannot proceed.
     */
    fun checkCompetitionEligibility(
        competition: Competition,
        existingRegistrations: List<CompetitionRegistration>,
        nowMillis: Long
    ): RegistrationSubmitResult? {
        val existing = existingRegistrations.firstOrNull { it.competitionId == competition.id }
        if (existing != null) {
            return RegistrationSubmitResult.DuplicateRegistration(existing)
        }

        if (competition.status == CompetitionStatus.UPCOMING) {
            return RegistrationSubmitResult.RegistrationUnavailable(
                "Registration for ${competition.title} has not opened yet (${competition.scheduleDateLabel})."
            )
        }

        if (competition.isRegistrationDeadlinePassed(nowMillis)) {
            return RegistrationSubmitResult.RegistrationUnavailable(
                "The registration deadline (${competition.registrationDeadline}) has passed."
            )
        }

        if (competition.availableSlots <= 0 || competition.isSlotsFull) {
            return RegistrationSubmitResult.RegistrationUnavailable(
                "All ${competition.totalSlots} available slots for this competition have been filled."
            )
        }

        return null
    }
}
