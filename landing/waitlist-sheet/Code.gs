// Google Apps Script web app for the Remnas landing page waitlist.
// It runs inside a Google Sheet (Extensions > Apps Script). Setup steps: README.md in this folder.

const SHEET_NAME = "Waitlist";
const VARIANTS = ["general", "parents"];
const MAX_EMAIL_LENGTH = 254;
const MAX_BODY_LENGTH = 1000;
const LOCK_TIMEOUT_MS = 10000;

function doPost(e) {
  let entry;
  try {
    entry = parseEntry(e);
  } catch (error) {
    return json({ ok: false, error: "invalid" });
  }
  if (!entry) {
    return json({ ok: false, error: "invalid" });
  }

  // The lock makes "check for the email, then add the row" one step. Without it, two requests
  // with the same email at the same time could both pass the check and add two rows.
  const lock = LockService.getScriptLock();
  try {
    lock.waitLock(LOCK_TIMEOUT_MS);
  } catch (error) {
    return json({ ok: false, error: "busy" });
  }
  try {
    const sheet = waitlistSheet();
    if (!hasEmail(sheet, entry.email)) {
      sheet.appendRow([new Date(), entry.email, entry.variant]);
    }
    // The answer is the same for a new and a repeated email. So the request is idempotent (safe
    // to send many times), and nobody can use it to check if an email is already on the list.
    return json({ ok: true });
  } catch (error) {
    return json({ ok: false, error: "server" });
  } finally {
    lock.releaseLock();
  }
}

// Returns { email, variant }, or null when the request is not valid.
function parseEntry(e) {
  const contents = e && e.postData ? e.postData.contents : "";
  if (!contents || contents.length > MAX_BODY_LENGTH) {
    return null;
  }
  const body = JSON.parse(contents);
  if (!body || typeof body.email !== "string" || typeof body.variant !== "string") {
    return null;
  }
  const email = body.email.trim().toLowerCase();
  if (!isValidEmail(email) || VARIANTS.indexOf(body.variant) === -1) {
    return null;
  }
  return { email: email, variant: body.variant };
}

// Keep this rule the same as `isValidWaitlistEmail` in landing/src/waitlist.ts. A leading "=", "+"
// or "-" is rejected because the sheet reads such a cell as a formula.
function isValidEmail(email) {
  return email.length <= MAX_EMAIL_LENGTH && /^[^\s@=+-][^\s@]*@[^\s@]+\.[^\s@]+$/.test(email);
}

// Creates the sheet tab and the header row on the first request.
function waitlistSheet() {
  const spreadsheet = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = spreadsheet.getSheetByName(SHEET_NAME) || spreadsheet.insertSheet(SHEET_NAME);
  if (sheet.getLastRow() === 0) {
    sheet.appendRow(["Signed up at", "Email", "Page version"]);
  }
  return sheet;
}

function hasEmail(sheet, email) {
  const lastRow = sheet.getLastRow();
  if (lastRow < 2) {
    return false;
  }
  const emails = sheet.getRange(2, 2, lastRow - 1, 1).getValues();
  return emails.some(function (row) {
    return row[0] === email;
  });
}

function json(payload) {
  return ContentService.createTextOutput(JSON.stringify(payload)).setMimeType(
    ContentService.MimeType.JSON,
  );
}
