import { useId } from 'react'

export default function ReferenceMultiSelect({ label, options, selected, onChange, error, name }) {
  const id = useId()
  function toggle(value) {
    onChange(selected.includes(value) ? selected.filter((item) => item !== value) : [...selected, value])
  }
  return (
    <fieldset className="reference-select" aria-describedby={`${id}-help${error ? ` ${id}-error` : ''}`} aria-invalid={!!error}>
      <legend>{label}</legend>
      <div className="reference-toolbar">
        <span className="selection-count">{selected.length ? `${selected.length} selected` : 'Unrestricted'}</span>
        <button type="button" className="button button-quiet" disabled={!selected.length} onClick={() => onChange([])} aria-label={`Clear ${label.toLowerCase()}`}>Clear selection</button>
      </div>
      <p id={`${id}-help`} className="field-help">No selection means no restriction. Select any options that apply.</p>
      <div className="reference-options">
        {options.map((option) => (
          <label className="reference-option" key={option.id}>
            <input type="checkbox" name={name} value={option.id} checked={selected.includes(String(option.id))} onChange={() => toggle(String(option.id))} />
            <span>{option.label}</span>
          </label>
        ))}
        {!options.length && <p className="field-help">No options available. This dimension remains unrestricted.</p>}
      </div>
      {error && <p className="field-error" id={`${id}-error`}>{error}</p>}
    </fieldset>
  )
}
