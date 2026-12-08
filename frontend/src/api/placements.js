import { parse, stringify, isLosslessNumber, LosslessNumber } from 'lossless-json'
import { ApiError, getCsrfToken, responseError } from './client'
import { validatePlacement, validId } from '../placement/validation'

// Keep server IDs and BigDecimal values exact as strings in UI state, numeric in JSON.
export function parsePlacementJson(text) {
  return parse(text, (_key, value) => isLosslessNumber(value) ? value.toString() : value)
}

export function placementBody(form) {
  const errors = validatePlacement(form)
  if (Object.keys(errors).length) throw new ApiError('Check the highlighted fields.', 400, 'VALIDATION_ERROR', errors)
  return stringify({
    organisationId: new LosslessNumber(String(form.organisationId)),
    profile: form.profile,
    description: form.description,
    domainIds: form.domainIds.map((id) => new LosslessNumber(String(id))),
    specialisationIds: form.specialisationIds.map((id) => new LosslessNumber(String(id))),
    minimumGrade: form.minimumGrade.trim() === '' ? null : new LosslessNumber(form.minimumGrade.trim()),
    maximumIntake: Number(form.maximumIntake.trim()),
  })
}

export async function loadPlacementOptions(signal) {
  const names = ['organisations', 'domains', 'specialisations']
  const lists = await Promise.all(names.map(async (name) => {
    const response = await fetch(`/api/placement-options/${name}`, { credentials: 'include', signal })
    if (!response.ok) throw await responseError(response)
    const options = parsePlacementJson(await response.text())
    if (!Array.isArray(options) || options.some((item) => !item || !validId(item.id))) throw new ApiError('The reference list could not be read. Please reload it.', 0, 'INVALID_RESPONSE')
    return options
  }))
  return Object.fromEntries(names.map((name, index) => [name, lists[index]]))
}

export async function createPlacement(form) {
  const body = placementBody(form)
  let csrf
  try { csrf = await getCsrfToken() } catch (error) {
    if (error instanceof ApiError) throw error
    throw new ApiError('Unable to get a security token. No offer was submitted. Please try again.')
  }
  let response
  try {
    response = await fetch('/api/placements', {
      method: 'POST', credentials: 'include',
      headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token }, body,
    })
  } catch {
    throw new ApiError('The connection was interrupted. The offer may have been saved. Verify with Outreach before submitting again.', 0, 'OUTCOME_UNKNOWN')
  }
  if (!response.ok) throw await responseError(response)
  try {
    const saved = parsePlacementJson(await response.text())
    if (response.status !== 201 || !validId(saved.id) || !saved.organisation || !Array.isArray(saved.domains) || !Array.isArray(saved.specialisations)) throw new Error('Invalid response')
    return saved
  } catch {
    throw new ApiError('The server accepted the request, but its confirmation could not be read. Verify the offer before submitting again.', 0, 'OUTCOME_UNKNOWN')
  }
}

export async function loadPlacements(signal) {
  const response = await fetch('/api/placements', { credentials: 'include', signal })
  if (!response.ok) throw await responseError(response)
  return parsePlacementJson(await response.text())
}
