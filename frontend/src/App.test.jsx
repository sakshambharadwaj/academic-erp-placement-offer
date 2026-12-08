import { render, screen, fireEvent, waitFor, within } from '@testing-library/react'
import { it, expect, vi } from 'vitest'
import App from './App'
import { reply, options, saved } from './test/fixtures'

const course = { id: 1, courseCode: 'CS101', name: 'Foundations', credits: 3, capacity: 40, schedule: 'Mon 09:00', specialization: 'Systems', prerequisites: [] }
function api({ account = { email: 'employee@example.edu', role: 'USER', hasLocalPassword: true, canCreatePlacement: true }, signedIn = true, postError } = {}) {
  let active = signedIn
  let courses = [{ ...course }]
  const fetch = vi.fn(async (url, config = {}) => {
    if (url === '/api/auth/me') return active ? reply(account) : reply({ code: 'UNAUTHENTICATED' }, 401)
    if (url === '/api/courses') return reply(courses)
    if (url === '/api/csrf') return reply({ headerName: 'X-CSRF-TOKEN', token: 'test-token' })
    if (url === '/api/auth/login') { active = true; return reply({}) }
    if (url === '/api/auth/register') return reply({}, 201)
    if (url === '/logout') { active = false; return reply({}) }
    if (url.startsWith('/api/placement-options/')) return reply(options[url.split('/').pop()])
    if (url === '/api/placements') {
      if (!config.method || config.method === 'GET') return reply([saved])
      if (postError) { if (postError.status === 401) active = false; return reply({ code: postError.code }, postError.status) }
      return reply(saved, 201)
    }
    if (url === '/api/courses/1' && config.method === 'PUT') { courses = [{ id: 1, ...JSON.parse(config.body), prerequisites: [] }]; return reply(courses[0]) }
    if (url === '/api/courses/1' && config.method === 'DELETE') { courses = []; return new Response(null, { status: 204 }) }
    throw new Error(`Unexpected URL ${url}`)
  })
  vi.stubGlobal('fetch', fetch)
  return fetch
}
async function openPlacement() {
  fireEvent.click(await screen.findByRole('button', { name: 'Create placement offer' }))
  await waitFor(() => expect(screen.getByLabelText('Organisation *')).toBeEnabled())
}
function fill() {
  for (const [label, value] of [['Organisation *', '1'], ['Job profile *', 'Engineer'], ['Job description *', 'Description'], ['Maximum intake *', '10']]) fireEvent.change(screen.getByLabelText(label), { target: { value } })
}
it.each(['ADMIN', 'USER'])('shows placement navigation for capability true with role %s', async (role) => {
  api({ account: { email: 'employee@example.edu', role, canCreatePlacement: true, hasLocalPassword: true } }); render(<App />)
  expect(await screen.findByRole('button', { name: 'Create placement offer' })).toBeInTheDocument()
  await openPlacement(); expect(screen.getByRole('heading', { name: 'Create placement offer' })).toBeInTheDocument()
})
it.each([['ADMIN', false], ['USER', false], ['ADMIN', undefined], ['USER', 'true']])('hides placement for %s capability=%s', async (role, canCreatePlacement) => {
  const fetch = api({ account: { email: 'ordinary@example.edu', role, canCreatePlacement, hasLocalPassword: true } }); render(<App />)
  await screen.findByText('Foundations')
  expect(screen.queryByRole('button', { name: 'View Offers' })).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Create placement offer' })).not.toBeInTheDocument()
  expect(screen.queryByLabelText('Organisation *')).not.toBeInTheDocument()
  expect(fetch.mock.calls.some(([url]) => url.startsWith('/api/placement'))).toBe(false)
})
it('preserves local login, Google entry and logout', async () => {
  const fetch = api({ signedIn: false }); render(<App />)
  await screen.findByRole('heading', { name: 'Sign in to Academic ERP' })
  expect(screen.getByRole('link', { name: 'Continue with Google' })).toHaveAttribute('href', '/oauth2/authorization/google')
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'employee@example.edu' } }); fireEvent.change(screen.getByLabelText(/^Password/), { target: { value: 'test-password' } })
  fireEvent.click(screen.getByRole('button', { name: 'Sign in', exact: true })); await screen.findByText('Foundations')
  const request = fetch.mock.calls.find(([url]) => url === '/api/auth/login')[1]
  expect(request.body.get('email')).toBe('employee@example.edu'); expect(request.headers['X-CSRF-TOKEN']).toBe('test-token')
  fireEvent.click(screen.getByRole('button', { name: 'Sign out' })); await screen.findByRole('heading', { name: 'Sign in to Academic ERP' })
  expect(fetch.mock.calls.find(([url]) => url === '/logout')[1].method).toBe('POST')
})
it('preserves registration', async () => {
  const fetch = api({ signedIn: false }); render(<App />)
  fireEvent.click(await screen.findByRole('button', { name: 'New here? Create an account' }))
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'new@example.edu' } }); fireEvent.change(screen.getByLabelText(/^Password/), { target: { value: 'test-password' } })
  fireEvent.click(screen.getByRole('button', { name: 'Create account', exact: true }))
  await screen.findByText('Account created. Sign in with your email and password.')
  expect(JSON.parse(fetch.mock.calls.find(([url]) => url === '/api/auth/register')[1].body)).toEqual({ email: 'new@example.edu', password: 'test-password' })
})
it('preserves Admin course update/delete', async () => {
  const fetch = api({ account: { email: 'admin@example.edu', role: 'ADMIN', canCreatePlacement: false, hasLocalPassword: true } }); vi.spyOn(window, 'confirm').mockReturnValue(true); render(<App />)
  fireEvent.click(await screen.findByRole('button', { name: 'Edit CS101' }))
  const dialog = screen.getByRole('dialog')
  fireEvent.change(within(dialog).getByLabelText(/Course name/), { target: { value: 'Updated foundations' } })
  fireEvent.click(within(dialog).getByRole('button', { name: 'Save changes' }))
  await screen.findByText('Updated foundations')
  expect(fetch.mock.calls.some(([url, config]) => url === '/api/courses/1' && config.method === 'PUT')).toBe(true)
  fireEvent.click(screen.getByRole('button', { name: 'Delete CS101' })); await screen.findByText('Your course catalog is empty')
})
it('keeps course mutations hidden for ordinary Users', async () => {
  api(); render(<App />); await screen.findByText('Foundations')
  expect(screen.queryByRole('button', { name: 'Edit CS101' })).not.toBeInTheDocument()
  await openPlacement(); fireEvent.click(screen.getByRole('button', { name: 'Courses', exact: true })); expect(screen.getByText('Foundations')).toBeInTheDocument()
})
it('revoked capability hides the form and navigation', async () => {
  api({ postError: { status: 403, code: 'FORBIDDEN' } }); render(<App />); await openPlacement(); fill()
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await screen.findByText(/Outreach access is no longer available/)
  expect(screen.queryByLabelText('Organisation *')).not.toBeInTheDocument(); expect(screen.queryByRole('button', { name: 'Create placement offer' })).not.toBeInTheDocument()
})
it('expired session returns to sign in and restores draft only after same-account login', async () => {
  api({ postError: { status: 401, code: 'UNAUTHENTICATED' } }); render(<App />); await openPlacement(); fill()
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await screen.findByRole('heading', { name: 'Sign in to Academic ERP' })
  expect(screen.queryByLabelText('Organisation *')).not.toBeInTheDocument()
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'employee@example.edu' } }); fireEvent.change(screen.getByLabelText(/^Password/), { target: { value: 'test-password' } }); fireEvent.click(screen.getByRole('button', { name: 'Sign in', exact: true }))
  await openPlacement(); expect(screen.getByLabelText('Job profile *')).toHaveValue('Engineer')
})
it('does not restore another account’s failed-auth draft', async () => {
  const account = { email: 'first@example.edu', role: 'USER', canCreatePlacement: true, hasLocalPassword: true }
  api({ account, postError: { status: 401, code: 'UNAUTHENTICATED' } }); render(<App />); await openPlacement(); fill()
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true })); await screen.findByRole('heading', { name: 'Sign in to Academic ERP' })
  account.email = 'second@example.edu'
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: account.email } }); fireEvent.change(screen.getByLabelText(/^Password/), { target: { value: 'test-password' } }); fireEvent.click(screen.getByRole('button', { name: 'Sign in', exact: true }))
  await openPlacement(); expect(screen.getByLabelText('Job profile *')).toHaveValue('')
})

it('opens read-only offers and can return to the working creation form', async () => {
  const fetch = api(); render(<App />)
  fireEvent.click(await screen.findByRole('button', { name: 'View Offers' }))
  expect(await screen.findByRole('table', { name: 'Placement offers' })).toBeInTheDocument()
  expect(screen.getByText(saved.profile)).toBeInTheDocument()
  expect(screen.getAllByText('Unrestricted')).toHaveLength(3)
  expect(fetch.mock.calls.filter(([url]) => url === '/api/placements')).toHaveLength(1)
  await openPlacement(); fill()
  fireEvent.click(screen.getByRole('button', { name: 'Create offer', exact: true }))
  expect(await screen.findByText('Placement #12 created')).toBeInTheDocument()
})
