# HourTally pay rules

How `apps/hourtally-engine` turns shifts into hours, pay and the overtime deduction. Everything is an estimate from what the worker enters.

## Hours
- Each job is counted on its own.
- Paid time is the shift's length minus its unpaid break. The break is spread evenly over the shift.
- A shift is cut at local midnight, in the time zone where it started. Hours go to the day, and so to the workweek and pay period, in which they were worked.
- Real elapsed time counts, so a night when the clocks change is an hour shorter or longer.

## Overtime
- Weekly overtime starts past 40 hours in a workweek, which starts on the day the worker picks.
- Daily overtime counts every hour of the shifts that start on a day, including the hours after midnight.
- An hour paid as daily overtime doesn't count toward the weekly limit again.
- California's extra rule for a seventh day in a row is not included. The app says so.

## Pay
- Straight pay is minutes times the rate saved with the shift, plus any extra hourly pay such as a night rate.
- The regular rate is the week's straight pay divided by its hours. The overtime extra is based on that rate.
- Overtime belongs to the pay period in which its workweek ends.

- Hours without a pay rate are left out of pay and of the regular rate, and the app says how many there are.
- A time sheet for any dates uses these same rules, so it always matches the app's own pay period.

## Deduction
- Only the "half" of federal time and a half counts: half the regular rate for the hours past 40 in a week, and never more than the extra that was really paid.
- Daily overtime in a week of 40 hours or less doesn't count.
- It counts in the year of the payday, not the year of the work.
- Workers who aren't covered by federal overtime rules, or are on the hospital 8 and 80 system, get no estimate. "Not sure" gets one with a warning.
- The limit is $12,500, or $25,000 on a joint return. It shrinks by $100 for each full $1,000 of income above $150,000, or $300,000 joint. Married couples have to file jointly.
- When the W-2 amount (box 12, code TT) is lower than the log, the W-2 is used.
- The limits are one table in `Deduction.kt`, for 2026 to 2028. Recheck them against the final IRS form each year.
