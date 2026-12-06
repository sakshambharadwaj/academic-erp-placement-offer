import { useEffect, useRef } from 'react'

export default function PlacementConfirmation({ offer, onAnother }) {
  const heading = useRef(null)
  useEffect(() => { heading.current?.focus() }, [])
  return (
    <section className="placement-confirmation" aria-labelledby="placement-saved-title">
      <p className="eyebrow">Offer saved</p>
      <h2 id="placement-saved-title" ref={heading} tabIndex={-1}>Placement #{offer.id} created</h2>
      <p role="status">Your placement offer has been saved successfully.</p>
      <dl className="offer-summary">
        <div><dt>Organisation</dt><dd>{offer.organisation.name || `Organisation #${offer.organisation.id}`}</dd></div>
        <div><dt>Profile</dt><dd>{offer.profile}</dd></div>
        <div><dt>Maximum intake</dt><dd>{offer.maximumIntake}</dd></div>
        <div><dt>Minimum grade</dt><dd>{offer.minimumGrade === null ? 'No minimum grade' : offer.minimumGrade}</dd></div>
        <div><dt>Domains</dt><dd>{offer.domains.length ? offer.domains.map((d) => d.label).join(', ') : 'Unrestricted domains'}</dd></div>
        <div><dt>Specialisations</dt><dd>{offer.specialisations.length ? offer.specialisations.map((s) => `${s.code}${s.name ? ` — ${s.name}` : ''}`).join(', ') : 'Unrestricted specialisations'}</dd></div>
        <div className="summary-wide"><dt>Description</dt><dd className="offer-description">{offer.description}</dd></div>
      </dl>
      <button type="button" className="button button-primary" onClick={onAnother}>Create another offer</button>
    </section>
  )
}
