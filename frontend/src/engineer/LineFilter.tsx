import { type Line, lineName, lines } from '../catalog'

export function LineFilter({ value, onChange }: { value: Line | ''; onChange: (line: Line | '') => void }) {
  return (
    <label className="inline">
      <span className="sr-only">Line</span>
      <select value={value} onChange={(event) => onChange(event.target.value as Line | '')}>
        <option value="">All lines</option>
        {lines.map((line) => <option key={line} value={line}>{lineName(line)}</option>)}
      </select>
    </label>
  )
}
