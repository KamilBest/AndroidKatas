package katas.bonus02

// TODO: write a parameterized test (@RunWith(Parameterized::class)) that checks that Pesel.parse
//  returns Invalid(INVALID_DATE) for these dates:
//  - 31 April,
//  - 29 February 1900 (not a leap year),
//  - month 00,
//  - day 00,
//  - month 93 (outside every century range).
//  Give every input a correct check digit: add a function in the companion object that takes
//  10 digits and appends the check digit. Then the test fails only because of the date, not the checksum.
