export const emptyPlacement = () => ({ organisationId: '', profile: '', description: '', domainIds: [], specialisationIds: [], minimumGrade: '', maximumIntake: '' })
export const validId = (id) => /^[1-9]\d*$/.test(String(id)) && BigInt(id) <= 9223372036854775807n
export const validGrade = (value) => /^-?(0|[1-9]\d{0,12})(\.\d{1,6})?$/.test(value)

export function validatePlacement(form) {
  const errors = {}
  if (!validId(form.organisationId)) errors.organisationId = 'Choose an existing organisation.'
  if (!form.profile.trim()) errors.profile = 'Enter a job profile.'
  else if (form.profile.length > 150) errors.profile = 'Use at most 150 characters.'
  if (!form.description.trim()) errors.description = 'Enter a job description.'
  else if (form.description.length > 5000) errors.description = 'Use at most 5,000 characters.'
  const intake = form.maximumIntake.trim()
  if (!/^[1-9]\d*$/.test(intake) || Number(intake) > 2147483647) errors.maximumIntake = 'Enter a whole number from 1 to 2,147,483,647.'
  const grade = form.minimumGrade.trim()
  if (grade && !validGrade(grade)) errors.minimumGrade = 'Use a plain decimal with at most 13 digits before and 6 after the decimal point.'
  for (const field of ['domainIds', 'specialisationIds']) {
    if (!Array.isArray(form[field]) || form[field].some((id) => !validId(id)) || new Set(form[field]).size !== form[field].length) errors[field] = 'Choose each available option at most once.'
  }
  return errors
}
