package com.dong.remna.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.common.FieldMessage

/**
 * The text of a field message, in the app language.
 *
 * A composable, like [domainErrorMessage], so the validators and the ViewModels need no `Context`.
 */
@Composable
fun FieldMessage.text(): String = when (this) {
    is FieldMessage.Key -> stringResource(stringId())
    is FieldMessage.TooLong -> stringResource(R.string.field_error_too_long, limit)
    is FieldMessage.Server -> text
}

private fun FieldMessage.Key.stringId(): Int = when (this) {
    FieldMessage.Key.TitleRequired -> R.string.field_error_title_required
    FieldMessage.Key.TitleTooLong -> R.string.field_error_title_too_long
    FieldMessage.Key.StartDateRequired -> R.string.field_error_start_date_required
    FieldMessage.Key.StartTimeRequired -> R.string.field_error_start_time_required
    FieldMessage.Key.EndDateRequired -> R.string.field_error_end_date_required
    FieldMessage.Key.EndTimeRequired -> R.string.field_error_end_time_required
    FieldMessage.Key.DateFormat -> R.string.field_error_date_format
    FieldMessage.Key.TimeFormat -> R.string.field_error_time_format
    FieldMessage.Key.TimeZoneInvalid -> R.string.field_error_timezone_invalid
    FieldMessage.Key.LocationTooLong -> R.string.field_error_location_too_long
    FieldMessage.Key.NotesTooLong -> R.string.field_error_notes_too_long
    FieldMessage.Key.ReminderOutOfRange -> R.string.field_error_reminder_out_of_range
    FieldMessage.Key.EndBeforeStart -> R.string.field_error_end_before_start
    FieldMessage.Key.LocalStartInvalid -> R.string.field_error_local_start_invalid
    FieldMessage.Key.LocalEndInvalid -> R.string.field_error_local_end_invalid
    FieldMessage.Key.DueDateForTime -> R.string.field_error_due_date_for_time
    FieldMessage.Key.DateRequired -> R.string.field_error_date_required
    FieldMessage.Key.TimeRequired -> R.string.field_error_time_required
    FieldMessage.Key.TermRequired -> R.string.field_error_term_required
    FieldMessage.Key.DefinitionRequired -> R.string.field_error_definition_required
    FieldMessage.Key.TextOrLinkRequired -> R.string.field_error_text_or_link_required
    FieldMessage.Key.NotALink -> R.string.field_error_not_a_link
    FieldMessage.Key.NameOrAddressRequired -> R.string.field_error_name_or_address_required
    FieldMessage.Key.NameRequired -> R.string.field_error_name_required
    FieldMessage.Key.PhoneOrEmailRequired -> R.string.field_error_phone_or_email_required
    FieldMessage.Key.NotAPhone -> R.string.field_error_not_a_phone
    FieldMessage.Key.NotAnEmail -> R.string.field_error_not_an_email
}
