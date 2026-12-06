import { describe, it, expect, vi } from 'vitest'
import { placementBody, parsePlacementJson, loadPlacementOptions, createPlacement } from './placements'
import { validatePlacement } from '../placement/validation'
import { validForm, options, saved, reply } from '../test/fixtures'

describe('placement contract', () => {
  it('sends numeric IDs and empty arrays/null grade', () => {
    expect(JSON.parse(placementBody(validForm()))).toEqual({ organisationId: 1, profile: 'Engineer', description: 'Graduate role', domainIds: [], specialisationIds: [], minimumGrade: null, maximumIntake: 10 })
  })
  it('preserves large Long IDs and BigDecimal precision as numeric JSON tokens', () => {
    const form = { ...validForm(), organisationId: '9223372036854775807', domainIds: ['9007199254740993'], minimumGrade: '1234567890123.123456' }
    const body = placementBody(form)
    expect(body).toContain('"organisationId":9223372036854775807')
    expect(body).toContain('"domainIds":[9007199254740993]')
    expect(body).toContain('"minimumGrade":1234567890123.123456')
    expect(parsePlacementJson(body).minimumGrade).toBe(form.minimumGrade)
    expect(parsePlacementJson(body).organisationId).toBe(form.organisationId)
  })
  it.each(['', '0', '-1', '1.5', '1.0', '1e2', '2147483648', 'NaN', 'Infinity'])('rejects intake %s', (maximumIntake) => {
    expect(validatePlacement({ ...validForm(), maximumIntake }).maximumIntake).toBeTruthy()
  })
  it.each(['1', '2147483647'])('accepts intake %s', (maximumIntake) => expect(validatePlacement({ ...validForm(), maximumIntake })).toEqual({}))
  it.each(['-1234567890123.123456', '0', '7.123456', '', '  '])('accepts grade without invented range: %s', (minimumGrade) => expect(validatePlacement({ ...validForm(), minimumGrade })).toEqual({}))
  it.each(['1e2', '1.1234567', '12345678901234', 'NaN', 'Infinity', '.5', '+1', '01'])('rejects grade %s', (minimumGrade) => expect(validatePlacement({ ...validForm(), minimumGrade }).minimumGrade).toBeTruthy())
  it.each([['profile', ' '], ['profile', 'x'.repeat(151)], ['description', ''], ['description', 'x'.repeat(5001)], ['organisationId', ''], ['domainIds', ['2', '2']], ['specialisationIds', ['-1']]])('validates %s', (field, value) => expect(validatePlacement({ ...validForm(), [field]: value })[field]).toBeTruthy())
  it('counts UTF-16 lengths including surrogate pairs', () => {
    expect(validatePlacement({ ...validForm(), profile: '😀'.repeat(75), description: 'x'.repeat(5000) })).toEqual({})
    expect(validatePlacement({ ...validForm(), profile: '😀'.repeat(76) }).profile).toBeTruthy()
  })
})

describe('authenticated API requests', () => {
  it('loads all DTO options with credentials and abort signal', async () => {
    const fetch = vi.fn(async (url) => reply(options[url.split('/').pop()]))
    vi.stubGlobal('fetch', fetch)
    const controller = new AbortController()
    const result = await loadPlacementOptions(controller.signal)
    expect(result.domains[0]).toEqual({ id: '2', label: options.domains[0].label })
    expect(result.specialisations[0].code).toBe('AI')
    for (const [, config] of fetch.mock.calls) expect(config).toEqual({ credentials: 'include', signal: controller.signal })
  })
  it('fetches CSRF and sends one POST without retries', async () => {
    const fetch = vi.fn().mockResolvedValueOnce(reply({ headerName: 'X-CSRF-TOKEN', token: 'test-token' })).mockResolvedValueOnce(reply(saved, 201))
    vi.stubGlobal('fetch', fetch)
    expect((await createPlacement(validForm())).id).toBe('12')
    expect(fetch).toHaveBeenCalledTimes(2)
    const [url, config] = fetch.mock.calls[1]
    expect(url).toBe('/api/placements')
    expect(config.credentials).toBe('include')
    expect(config.headers['X-CSRF-TOKEN']).toBe('test-token')
    expect(JSON.parse(config.body).minimumGrade).toBeNull()
  })
  it('does not POST when getting CSRF fails', async () => {
    const fetch = vi.fn().mockRejectedValue(new TypeError('network'))
    vi.stubGlobal('fetch', fetch)
    await expect(createPlacement(validForm())).rejects.toThrow('No offer was submitted')
    expect(fetch).toHaveBeenCalledTimes(1)
  })
  it('does not retry an ambiguous POST failure', async () => {
    const fetch = vi.fn().mockResolvedValueOnce(reply({ headerName: 'X-CSRF-TOKEN', token: 'test' })).mockRejectedValueOnce(new TypeError('network'))
    vi.stubGlobal('fetch', fetch)
    await expect(createPlacement(validForm())).rejects.toMatchObject({ code: 'OUTCOME_UNKNOWN' })
    expect(fetch).toHaveBeenCalledTimes(2)
  })
  it('treats unreadable successful confirmation as ambiguous', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(reply({ headerName: 'X-CSRF-TOKEN', token: 'test' })).mockResolvedValueOnce(new Response('invalid', { status: 201 })))
    await expect(createPlacement(validForm())).rejects.toMatchObject({ code: 'OUTCOME_UNKNOWN' })
  })
  it('does not treat failed lookup as an empty list', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(reply({ code: 'INTERNAL_ERROR', message: 'private stack detail' }, 500)))
    await expect(loadPlacementOptions()).rejects.toThrow('server could not complete')
  })
  it('retains structured server errors', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(reply({ headerName: 'X-CSRF-TOKEN', token: 'test' })).mockResolvedValueOnce(reply({ code: 'INVALID_REFERENCE', message: 'Missing reference', fieldErrors: { domainIds: 'No longer exists' } }, 400)))
    await expect(createPlacement(validForm())).rejects.toMatchObject({ status: 400, code: 'INVALID_REFERENCE', fieldErrors: { domainIds: 'No longer exists' } })
  })
})
