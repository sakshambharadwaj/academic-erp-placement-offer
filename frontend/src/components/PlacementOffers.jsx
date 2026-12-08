import { useEffect, useState } from 'react'
import { loadPlacements } from '../api/placements'

export default function PlacementOffers() {
  const [offers, setOffers] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    loadPlacements(controller.signal).then((result) => {
      if (!controller.signal.aborted) setOffers(result)
    }).catch((failure) => {
      if (!controller.signal.aborted) setError(failure.message || 'Unable to load placement offers.')
    })
    return () => controller.abort()
  }, [])

  return (
    <main className="dashboard">
      <section className="page-heading"><h1>View All Placement Offers</h1></section>
      {error ? <p className="alert alert-error" role="alert">{error}</p>
        : offers === null ? <p role="status">Loading placement offers…</p>
          : offers.length === 0 ? <p role="status">No placement offers yet.</p>
            : <div className="table-scroll">
              <table aria-label="Placement offers">
                <thead><tr>{['Placement ID', 'Organisation', 'Job Profile', 'Domains', 'Specialisations', 'Minimum Grade', 'Maximum Intake'].map((label) => <th scope="col" key={label}>{label}</th>)}</tr></thead>
                <tbody>{offers.map((offer) => <tr key={offer.id}>
                  <td>{offer.id}</td>
                  <td>{offer.organisation.name || `Organisation #${offer.organisation.id}`}</td>
                  <td>{offer.profile}</td>
                  <td>{offer.domains.length ? offer.domains.map((d) => d.label).join(', ') : 'Unrestricted'}</td>
                  <td>{offer.specialisations.length ? offer.specialisations.map((s) => [s.code, s.name].filter(Boolean).join(' — ') || `Specialisation #${s.id}`).join(', ') : 'Unrestricted'}</td>
                  <td>{offer.minimumGrade === null ? 'Unrestricted' : offer.minimumGrade}</td>
                  <td>{offer.maximumIntake}</td>
                </tr>)}</tbody>
              </table>
            </div>}
    </main>
  )
}
