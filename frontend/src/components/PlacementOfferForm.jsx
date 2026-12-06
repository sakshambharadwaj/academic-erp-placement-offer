import { useEffect, useRef, useState } from 'react'
import { createPlacement, loadPlacementOptions } from '../api/placements'
import { emptyPlacement, validatePlacement } from '../placement/validation'
import ReferenceMultiSelect from './ReferenceMultiSelect'
import PlacementConfirmation from './PlacementConfirmation'
import './PlacementOfferForm.css'

export default function PlacementOfferForm({ initialValues, onAccessFailure, onBusyChange, onSaved }) {
  const [form, setForm] = useState(() => initialValues || emptyPlacement())
  const [options, setOptions] = useState(null)
  const [lookupError, setLookupError] = useState('')
  const [reload, setReload] = useState(0)
  const [errors, setErrors] = useState({})
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [saved, setSaved] = useState(null)
  const [unknownOutcome, setUnknownOutcome] = useState(false)
  const inFlight = useRef(false)
  const live = useRef(true)
  const errorSummary = useRef(null)
  const latest = useRef({ form, onAccessFailure })
  useEffect(() => { latest.current = { form, onAccessFailure } }, [form, onAccessFailure])
  useEffect(() => {
    live.current = true
    const controller = new AbortController()
    loadPlacementOptions(controller.signal).then((data) => {
      if (!controller.signal.aborted) setOptions(data)
    }).catch((error) => {
      if (controller.signal.aborted) return
      if (error.status === 401 || (error.status === 403 && error.code !== 'CSRF_INVALID')) {
        latest.current.onAccessFailure?.(error, latest.current.form)
      } else setLookupError('Reference lists could not be loaded. Your selections have not been changed. Please try again.')
    })
    return () => { live.current = false; controller.abort() }
  }, [reload])
  useEffect(() => { if (message) errorSummary.current?.focus() }, [message])

  function change(name, value) {
    setForm((previous) => ({ ...previous, [name]: value }))
    setErrors((previous) => ({ ...previous, [name]: undefined }))
  }
  function retryLookups() { setLookupError(''); setOptions(null); setReload((value) => value + 1) }

  async function submit(event) {
    event.preventDefault()
    if (inFlight.current || saved || unknownOutcome || !options?.organisations.length) return
    const validation = validatePlacement(form)
    if (!options.organisations.some((o) => String(o.id) === form.organisationId)) validation.organisationId = 'Choose an available organisation.'
    for (const [field, list] of [['domainIds', options.domains], ['specialisationIds', options.specialisations]]) {
      if (form[field].some((id) => !list.some((option) => String(option.id) === id))) validation[field] = 'An option is no longer available. Clear or update this selection.'
    }
    setErrors(validation)
    if (Object.keys(validation).length) { setMessage('Check the highlighted fields before creating the offer.'); errorSummary.current?.focus(); return }
    inFlight.current = true
    setBusy(true); onBusyChange?.(true); setMessage('')
    try {
      const offer = await createPlacement(form)
      if (!live.current) return
      setSaved(offer); onSaved?.()
    } catch (error) {
      if (!live.current) return
      if (error.status === 401 || (error.status === 403 && error.code !== 'CSRF_INVALID')) {
        onAccessFailure?.(error, form)
      } else {
        const fields = {}
        for (const [key, value] of Object.entries(error.fieldErrors || {})) fields[key.split(/[.[]/)[0]] = String(value)
        setErrors(fields)
        if (error.code === 'CSRF_INVALID') setMessage('Your security token expired. Your entries are preserved. Submit again to request a fresh token.')
        else if (error.code === 'INVALID_REFERENCE') setMessage('A selected record is no longer available. Reload reference lists and review the highlighted selection.')
        else if (error.status === 409) setMessage('The offer conflicts with a recent database change. Your entries are preserved; review the selections before trying again.')
        else if (error.code === 'OUTCOME_UNKNOWN') { setUnknownOutcome(true); setMessage(error.message) }
        else setMessage(error.message || 'Unable to create the offer. Your entries have been kept.')
      }
    } finally {
      inFlight.current = false
      if (live.current) setBusy(false)
      onBusyChange?.(false)
    }
  }
  const disabled = busy || !options || !!lookupError || !options.organisations.length
  function field(name) { return { id: `placement-${name}`, name, value: form[name], onChange: (e) => change(name, e.target.value), 'aria-invalid': !!errors[name], 'aria-describedby': errors[name] ? `${name}-error` : undefined } }
  function error(name) { return errors[name] && <p id={`${name}-error`} className="field-error">{errors[name]}</p> }

  return (
    <main className="dashboard placement-page">
      <header className="page-heading">
        <div><p className="eyebrow">Outreach <span>/</span> Placements</p><h1>Create placement offer</h1><p className="page-subtitle">Connect an organisation with eligible students.</p></div>
        <span className="placement-step">New offer</span>
      </header>
      {saved ? <PlacementConfirmation offer={saved} onAnother={() => { setSaved(null); setForm(emptyPlacement()); setErrors({}); setMessage(''); retryLookups() }} /> : (
        <>
          {!options && !lookupError && <p className="lookup-status" role="status">Loading organisation and eligibility options…</p>}
          {lookupError && <div className="alert alert-error" role="alert"><span>{lookupError}</span><button type="button" className="button button-secondary" onClick={retryLookups}>Retry reference lists</button></div>}
          {options && !options.organisations.length && <p className="alert alert-error" role="alert">No organisations are available. Ask the master-data administrator to add an organisation before creating an offer.</p>}
          <form className="placement-card" onSubmit={submit} noValidate aria-busy={busy}>
            {message && <div className="form-error placement-error-summary" role="alert" tabIndex={-1} ref={errorSummary}>{message}</div>}
            <fieldset className="placement-fields" disabled={disabled}>
              <legend className="sr-only">Placement offer details</legend>
              <section className="placement-section" aria-labelledby="offer-details-heading">
                <h2 id="offer-details-heading">Offer details</h2><p className="section-description">Choose an existing organisation and describe the role. Required fields are marked *.</p>
                <div className="form-grid">
                  <div className="form-field form-field-wide"><label htmlFor="placement-organisationId">Organisation *</label><select {...field('organisationId')} required><option value="">Choose an organisation</option>{options?.organisations.map((o) => <option key={o.id} value={o.id}>{o.name || `Organisation #${o.id}`}</option>)}</select>{error('organisationId')}</div>
                  <div className="form-field form-field-wide"><label htmlFor="placement-profile">Job profile *</label><input {...field('profile')} maxLength={150} required placeholder="e.g. Graduate Software Engineer" />{error('profile')}<small>{form.profile.length}/150 characters</small></div>
                  <div className="form-field form-field-wide"><label htmlFor="placement-description">Job description *</label><textarea {...field('description')} maxLength={5000} rows={5} required placeholder="Describe the responsibilities and opportunity." />{error('description')}<small>{form.description.length}/5,000 characters</small></div>
                </div>
              </section>
              <section className="placement-section" aria-labelledby="eligibility-heading">
                <h2 id="eligibility-heading">Eligibility</h2><p className="section-description">Selections are independent. Leave either list empty to keep that dimension unrestricted.</p>
                {options ? <div className="eligibility-grid">
                  <ReferenceMultiSelect label="Domains" name="domainIds" options={options?.domains || []} selected={form.domainIds} onChange={(value) => change('domainIds', value)} error={errors.domainIds} />
                  <ReferenceMultiSelect label="Specialisations" name="specialisationIds" options={(options?.specialisations || []).map((s) => ({ id: s.id, label: `${s.code}${s.name ? ` — ${s.name}` : ''}` }))} selected={form.specialisationIds} onChange={(value) => change('specialisationIds', value)} error={errors.specialisationIds} />
                </div> : <p className="field-help">Eligibility choices will appear after all reference lists load successfully.</p>}
              </section>
              <section className="placement-section" aria-labelledby="intake-heading">
                <h2 id="intake-heading">Grade and intake</h2>
                <div className="form-grid">
                  <div className="form-field"><label htmlFor="placement-minimumGrade">Minimum grade (optional)</label><input {...field('minimumGrade')} type="text" inputMode="decimal" placeholder="No minimum grade" />{error('minimumGrade')}<small>Leave blank for no minimum. Up to 6 decimal places; no grade scale is assumed.</small></div>
                  <div className="form-field"><label htmlFor="placement-maximumIntake">Maximum intake *</label><input {...field('maximumIntake')} type="text" inputMode="numeric" required placeholder="e.g. 10" />{error('maximumIntake')}<small>A whole number from 1 to 2,147,483,647.</small></div>
                </div>
              </section>
            </fieldset>
            <footer className="placement-actions">
              <button type="button" className="button button-secondary" disabled={busy} onClick={retryLookups}>Reload reference lists</button>
              <button type="submit" className="button button-primary" disabled={disabled || unknownOutcome}>{busy ? 'Creating offer…' : 'Create offer'}</button>
            </footer>
            {unknownOutcome && <p className="field-help">Submission is paused to prevent a duplicate. Contact Outreach to confirm the result before starting a new offer.</p>}
            <span className="sr-only" role="status">{busy ? 'Creating your offer. Please wait.' : ''}</span>
          </form>
        </>
      )}
    </main>
  )
}
