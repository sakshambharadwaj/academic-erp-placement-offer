import { render, screen } from '@testing-library/react'
import { it, expect, vi } from 'vitest'
import PlacementOffers from './PlacementOffers'
import { reply, saved, options, deferred } from '../test/fixtures'

it('shows loading then an empty list without mutations', async () => {
  const pending = deferred()
  const fetch = vi.fn().mockReturnValue(pending.promise)
  vi.stubGlobal('fetch', fetch)
  render(<PlacementOffers />)
  expect(screen.getByRole('status')).toHaveTextContent('Loading')
  pending.resolve(reply([]))
  expect(await screen.findByText('No placement offers yet.')).toBeInTheDocument()
  expect(fetch).toHaveBeenCalledExactlyOnceWith('/api/placements', { credentials: 'include', signal: expect.any(AbortSignal) })
})

it('renders restrictions, zero grade and exact IDs/decimals', async () => {
  const text = JSON.stringify([{ ...saved, domains: options.domains, specialisations: options.specialisations, minimumGrade: 0 }, { ...saved, id: 'LONG_ID', minimumGrade: 'GRADE' }])
    .replace('"LONG_ID"', '9223372036854775807').replace('"GRADE"', '1234567890123.123456')
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(text)))
  render(<PlacementOffers />)
  await screen.findByRole('table')
  expect(screen.getByText('9223372036854775807')).toBeInTheDocument()
  expect(screen.getByText('1234567890123.123456')).toBeInTheDocument()
  expect(screen.getByText('0')).toBeInTheDocument()
  expect(screen.getByText(options.domains.map((d) => d.label).join(', '))).toBeInTheDocument()
  expect(screen.getByText(/AI — Artificial Intelligence, SYS — Systems/)).toBeInTheDocument()
  expect(screen.getAllByRole('columnheader')).toHaveLength(7)
})

it.each([401, 403, 500])('shows a %s failure instead of an empty list', async (status) => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(reply({ code: 'FORBIDDEN' }, status)))
  render(<PlacementOffers />)
  expect(await screen.findByRole('alert')).not.toBeEmptyDOMElement()
  expect(screen.queryByText('No placement offers yet.')).not.toBeInTheDocument()
})
