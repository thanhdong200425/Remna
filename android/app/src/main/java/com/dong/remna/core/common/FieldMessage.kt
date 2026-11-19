package com.dong.remna.core.common

/**
 * A message under one form field.
 *
 * The validators in this package are plain Kotlin, so they cannot read string resources. They
 * return a [Key] or a [TooLong], and the screen turns it into text in the app language with
 * `FieldMessage.text()` in `core/ui`. This also keeps the validator tests free of Android.
 */
sealed interface FieldMessage {

    /** One value per fixed sentence. Sentences with the same English text share one key. */
    enum class Key : FieldMessage {
        /** "Title is required." */
        TitleRequired,

        /** "Use 200 characters or fewer." The title of an event. */
        TitleTooLong,

        /** "Start date is required." */
        StartDateRequired,

        /** "Start time is required." */
        StartTimeRequired,

        /** "End date is required." */
        EndDateRequired,

        /** "End time is required." */
        EndTimeRequired,

        /** "Use YYYY-MM-DD." */
        DateFormat,

        /** "Use 24-hour HH:mm." */
        TimeFormat,

        /** "Enter a valid IANA timezone." */
        TimeZoneInvalid,

        /** "Use 500 characters or fewer." The location of an event. */
        LocationTooLong,

        /** "Use 5,000 characters or fewer." The notes of an event. */
        NotesTooLong,

        /** "Enter 0 to 10,080 minutes." */
        ReminderOutOfRange,

        /** "End must be after start." */
        EndBeforeStart,

        /** "Enter a valid local start date and time." The server's sentence. */
        LocalStartInvalid,

        /** "Enter a valid local end date and time." The server's sentence. */
        LocalEndInvalid,

        /** "Add a due date for this time." */
        DueDateForTime,

        /** "Date is required." */
        DateRequired,

        /** "Time is required." */
        TimeRequired,

        /** "Term is required." */
        TermRequired,

        /** "Definition is required." */
        DefinitionRequired,

        /** "Add text or a link." */
        TextOrLinkRequired,

        /** "This is not a web link." */
        NotALink,

        /** "Add a name or an address." */
        NameOrAddressRequired,

        /** "Name is required." */
        NameRequired,

        /** "Add a phone number or an email." */
        PhoneOrEmailRequired,

        /** "This is not a phone number." */
        NotAPhone,

        /** "This is not an email address." */
        NotAnEmail,
    }

    /**
     * "Keep this under [limit] characters."
     *
     * The limit is a number with no thousands separator, for example 1000.
     */
    data class TooLong(val limit: Int) : FieldMessage

    /** A sentence from the server's `fieldErrors`. The screen shows it as it is. */
    data class Server(val text: String) : FieldMessage
}
