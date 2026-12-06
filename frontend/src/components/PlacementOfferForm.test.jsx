import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { it, expect, vi } from 'vitest'
import PlacementOfferForm from './PlacementOfferForm'
import { validForm, options, saved, reply, deferred } from '../test/fixtures'

function api({ lists = options, post = () => reply(saved, 201), lookup } = {}) {
  const fetch = vi.fn(async (url, config) => {
    if (url === '/api/csrf') return reply({ headerName: 'X-CSRF-TOKEN', token: 'test-token' })
    if (url === '/api/placements') return post(config)
    if (lookup) return lookup(url, config)
    return reply(lists[url.split('/').pop()])
  })
  vi.stubGlobal('fetch', fetch)
  return fetch
}
async function ready(props = {}) {
  const result = render(<PlacementOfferForm {...props} />)
  await waitFor(() => expect(screen.getByLabelText('Organisation *')).toBeEnabled())
  return result
}
function fill() {
  fireEvent.change(screen.getByLabelText('Organisation *'), { target: { value: '1' } })
  fireEvent.change(screen.getByLabelText('Job profile *'), { target: { value: 'Engineer' } })
  fireEvent.change(screen.getByLabelText('Job description *'), { target: { value: 'Graduate role' } })
  fireEvent.change(screen.getByLabelText('Maximum intake *'), { target: { value: '10' } })
}
const combinations = [0, 1, 2].flatMap((d) => [0, 1, 2].map((s) => [d, s]))
it.each(combinations)('submits independent selections domains=%i specialisations=%i', async (d, s) => {
  const fetch = api()
  await ready(); fill()
  for (let i = 0; i < d; i++) fireEvent.click(screen.getByLabelText(options.domains[i].label))
  for (let i = 0; i < s; i++) fireEvent.click(screen.getByLabelText(`${options.specialisations[i].code} — ${options.specialisations[i].name}`))
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true }))
  await screen.findByRole('heading', { name: 'Placement #12 created' })
  const body = JSON.parse(fetch.mock.calls.find(([url]) => url === '/api/placements')[1].body)
  expect(body.domainIds).toEqual([2, 3].slice(0, d)); expect(body.specialisationIds).toEqual([4, 5].slice(0, s)); expect(body.minimumGrade).toBeNull()
  expect(screen.getByText('Saved server profile')).toBeInTheDocument()
  expect(screen.getByText('Unrestricted domains')).toBeInTheDocument()
  expect(screen.getByText('Unrestricted specialisations')).toBeInTheDocument()
  expect(screen.getByText('No minimum grade')).toBeInTheDocument()
})
it('clears choices and supports checkbox keyboard input', async () => {
  const fetch = api(); await ready(); fill(); const user = userEvent.setup()
  const checkbox = screen.getByLabelText(options.domains[0].label)
  checkbox.focus(); await user.keyboard(' '); expect(checkbox).toBeChecked()
  fireEvent.click(screen.getByLabelText('AI — Artificial Intelligence'))
  fireEvent.click(screen.getByRole('button', { name: 'Clear domains' })); fireEvent.click(screen.getByRole('button', { name: 'Clear specialisations' }))
  expect(checkbox).not.toBeChecked()
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await screen.findByText('Placement #12 created')
  const body = JSON.parse(fetch.mock.calls.find(([url]) => url === '/api/placements')[1].body)
  expect(body.domainIds).toEqual([]); expect(body.specialisationIds).toEqual([])
})
it('shows loading and does not allow submission or imply loaded empty choices', async () => {
  const pending = deferred(); api({ lookup: () => pending.promise }); const { unmount } = render(<PlacementOfferForm />)
  expect(screen.getByText(/Loading organisation/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Create offer', exact: true })).toBeDisabled()
  expect(screen.queryByText('No options available. This dimension remains unrestricted.')).not.toBeInTheDocument()
  unmount()
})
it('aborts reference loading when unmounted', () => {
  const pending = deferred(); const fetch = api({ lookup: () => pending.promise }); const { unmount } = render(<PlacementOfferForm />)
  const signal = fetch.mock.calls[0][1].signal; unmount(); expect(signal.aborted).toBe(true)
})
it('distinguishes no organisations from unrestricted empty domain lists', async () => {
  api({ lists: { organisations: [], domains: [], specialisations: [] } }); render(<PlacementOfferForm />)
  await screen.findByText(/No organisations are available/)
  expect(screen.getByRole('button', { name: 'Create offer', exact: true })).toBeDisabled()
})
it('allows empty successful eligibility lists', async () => {
  api({ lists: { ...options, domains: [], specialisations: [] } }); await ready(); fill()
  expect(screen.getAllByText('No options available. This dimension remains unrestricted.')).toHaveLength(2)
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await screen.findByText('Placement #12 created')
})
it('keeps failed lookup separate from empty data and permits retry', async () => {
  const fetch = api({ lookup: () => reply({}, 500) }); render(<PlacementOfferForm />)
  await screen.findByText(/Reference lists could not be loaded/)
  expect(screen.getByRole('button', { name: 'Create offer', exact: true })).toBeDisabled()
  fetch.mockImplementation(async (url) => reply(options[url.split('/').pop()]))
  fireEvent.click(screen.getByRole('button', { name: 'Retry reference lists' })); await waitFor(() => expect(screen.getByLabelText('Organisation *')).toBeEnabled())
})
it.each([
  ['profile', ' ', 'Enter a job profile.'], ['profile', 'x'.repeat(151), 'Use at most 150 characters.'],
  ['description', '', 'Enter a job description.'], ['description', 'x'.repeat(5001), 'Use at most 5,000 characters.'],
  ['maximumIntake', '1.5', 'Enter a whole number from 1 to 2,147,483,647.'],
  ['maximumIntake', '2147483648', 'Enter a whole number from 1 to 2,147,483,647.'],
  ['minimumGrade', '1e2', 'Use a plain decimal with at most 13 digits before and 6 after the decimal point.'],
])('displays validation beside %s', async (field, value, message) => {
  const fetch = api(); await ready({ initialValues: { ...validForm(), [field]: value } })
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true }))
  expect(await screen.findByText(message)).toBeInTheDocument()
  expect(fetch.mock.calls.filter(([url]) => url === '/api/placements')).toHaveLength(0)
})
it('shows backend field errors and preserves values', async () => {
  api({ post: () => reply({ code: 'INVALID_REFERENCE', message: 'Missing ID', fieldErrors: { 'domainIds[0]': 'Domain no longer exists' } }, 400) })
  await ready(); fill(); fireEvent.click(screen.getByLabelText(options.domains[0].label)); fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true }))
  await screen.findByText('Domain no longer exists'); expect(screen.getByLabelText('Job profile *')).toHaveValue('Engineer'); expect(screen.getByLabelText(options.domains[0].label)).toBeChecked()
})
it.each([[401, 'UNAUTHENTICATED'], [403, 'FORBIDDEN']])('passes %i auth failures and draft to the shell', async (status, code) => {
  const onAccessFailure = vi.fn(); api({ post: () => reply({ code }, status) }); await ready({ onAccessFailure }); fill()
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await waitFor(() => expect(onAccessFailure).toHaveBeenCalledWith(expect.objectContaining({ status, code }), expect.objectContaining({ profile: 'Engineer' })))
})
it('CSRF failure retains the form and waits for explicit retry', async () => {
  const onAccessFailure = vi.fn(); const fetch = api({ post: () => reply({ code: 'CSRF_INVALID' }, 403) }); await ready({ onAccessFailure }); fill()
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await screen.findByText(/Your security token expired/)
  expect(onAccessFailure).not.toHaveBeenCalled(); expect(screen.getByLabelText('Job profile *')).toHaveValue('Engineer'); expect(fetch.mock.calls.filter(([url]) => url === '/api/placements')).toHaveLength(1)
})
it.each([[409, /conflicts with a recent database change/], [500, /server could not complete/]])('handles %i without erasing draft', async (status, message) => {
  api({ post: () => reply({ message: 'internal details' }, status) }); await ready(); fill(); fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true }))
  await screen.findByText(message); expect(screen.getByLabelText('Job profile *')).toHaveValue('Engineer'); expect(screen.queryByText('internal details')).not.toBeInTheDocument()
})
it('prevents double submit and does not resubmit after confirmation', async () => {
  const pending = deferred(); const fetch = api({ post: () => pending.promise }); await ready(); fill()
  const form = screen.getByLabelText('Job profile *').closest('form')
  fireEvent.submit(form); fireEvent.submit(form)
  await waitFor(() => expect(fetch.mock.calls.filter(([url]) => url === '/api/placements')).toHaveLength(1))
  expect(screen.getByRole('button', { name: 'Creating offer…' })).toBeDisabled()
  pending.resolve(reply({ ...saved, domains: options.domains, specialisations: options.specialisations, minimumGrade: 7.5 }, 201))
  await screen.findByText('Placement #12 created')
  expect(screen.getByText('7.5')).toBeInTheDocument(); expect(screen.getByText(/AI — Artificial Intelligence, SYS — Systems/)).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Create another offer' }))
  await waitFor(() => expect(screen.getByLabelText('Organisation *')).toBeEnabled())
  expect(screen.getByLabelText('Job profile *')).toHaveValue(''); expect(fetch.mock.calls.filter(([url]) => url === '/api/placements')).toHaveLength(1)
})
it('pauses submission after an ambiguous network failure', async () => {
  const fetch = api({ post: () => { throw new TypeError('network') } }); await ready(); fill(); fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true }))
  await screen.findByText(/The offer may have been saved/); expect(screen.getByRole('button', { name: 'Create offer', exact: true })).toBeDisabled(); expect(fetch.mock.calls.filter(([url]) => url === '/api/placements')).toHaveLength(1)
})
it('renders server text safely', async () => {
  api({ post: () => reply({ ...saved, profile: '<img src=x onerror=alert(1)>' }, 201) }); await ready(); fill(); fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await screen.findByText('<img src=x onerror=alert(1)>'); expect(screen.queryByRole('img')).not.toBeInTheDocument()
})
it('reports lookup authorization failure to the shell without offering empty lists', async () => {
  const onAccessFailure = vi.fn(); api({ lookup: () => reply({ code: 'FORBIDDEN' }, 403) }); render(<PlacementOfferForm onAccessFailure={onAccessFailure} />)
  await waitFor(() => expect(onAccessFailure).toHaveBeenCalledWith(expect.objectContaining({ status: 403 }), expect.any(Object)))
  expect(screen.getByRole('button', { name: 'Create offer', exact: true })).toBeDisabled()
  expect(screen.queryByText('No options available. This dimension remains unrestricted.')).not.toBeInTheDocument()
})
