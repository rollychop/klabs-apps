# HourTally: disclaimer and privacy text for the app

Ready to use as string resources. Keep the wording consistent with the store listing.

## Setup, first step
> Your hours and pay stay on this phone. No account needed.

Not "Everything stays on this phone": the ads SDK sends device and usage data.

## Settings > About and sources
**Not a government app**
HourTally is an independent app. It is not affiliated with, endorsed by or representing the IRS, the U.S. Department of Labor or any government agency.

**Estimates only**
Pay and deduction figures are estimates based on what you enter. They are not tax, legal or payroll advice. Your employer's records and your W-2 may differ.

**Official sources**
- IRS overtime deduction fact sheet: https://www.irs.gov/pub/taxpros/fs-2026-13.pdf
- Department of Labor overtime rules: https://www.dol.gov/agencies/whd/fact-sheets/23-flsa-overtime-pay

## Overtime deduction tab
Always visible, near the result:
> Estimate only, not tax advice. HourTally is not a government app. [How this works and sources]

W-2 check, for tax years 2026 to 2028:
> Overtime missing from your W-2 (box 12, code TT) can't be counted. If the amount looks wrong, ask your employer about a corrected W-2c.

## Export and backup
Shown before the file picker or share sheet:
> This file contains your work and pay details and isn't encrypted. Save it somewhere you trust.

## Settings > Delete all data
Button: `Delete all data`
Title: `Delete all data?`
> This removes every job, shift and tax figure from this phone. It can't be undone. Files you exported or backed up are not deleted.

(Theme, motion and haptics choices are kept, so the text must not say "every setting".)

Actions: `Delete` and `Keep my data`

## Settings > Privacy
- `Privacy policy`: opens the public policy page
- `Privacy choices`: reopens the ad consent form. Show it only when the consent SDK says it is required.
