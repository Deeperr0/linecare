import { type RefObject, useLayoutEffect, useRef } from 'react'

const bottles = [-40, 0, 40, 80, 120, 160, 200]

function Bottle({ x, full, filling }: { x: number; full: boolean; filling: boolean }) {
  return (
    <g transform={`translate(${x} 0)`}>
      <path className="glass" d="M15 48h10v6l4 5v19H11V59l4-5z" />
      {(full || filling) && <path className={filling ? 'liquid rising' : 'liquid'} d="M13 62h14v14H13z" />}
    </g>
  )
}

/**
 * A drawing of the line. Each bottle moves one place, waits while the machine works, and then
 * starts over, so the same few bottles look like an endless row. The bottle that waits under the
 * filling machine fills up. The change from bottle to box is hidden behind the packing machine.
 */
export function Machine({ kind, stopped = false }: { kind: 'filling' | 'packing'; stopped?: boolean }) {
  const svg = useRef<SVGSVGElement>(null)
  useBelt(svg, stopped)
  return (
    <svg ref={svg} className={stopped ? 'machine halted' : 'machine'} viewBox="0 0 240 100" aria-hidden>
      <path className="frame" d="M192 79V20" />
      <rect className="lamp-red" x="187" y="8" width="10" height="9" rx="2" />
      <rect className="lamp-green" x="187" y="18" width="10" height="9" rx="2" />
      <g className="items">
        {bottles.map((x) => kind === 'packing' && x >= 120
          ? <g key={x}><path className="box" d={`M${x + 4} 53h32v25h-32z`} /><path className="tape" d={`M${x + 17} 53h6v9h-6z`} /></g>
          : <Bottle key={x} x={x} full={kind === 'packing' || x >= 120} filling={kind === 'filling' && x === 80} />)}
      </g>
      <path className="belt" d="M0 79h240v9H0z" />
      {[10, 50, 90, 130, 170, 210].map((x) => <circle key={x} className="roller" cx={x + 10} cy="83.5" r="2.5" />)}
      <path className="frame" d="M40 88v12M200 88v12" />
      {kind === 'filling'
        ? <><path className="stream" d="M139 46h2v28h-2z" /><path className="nozzle dips" d="M136 36h8v12h-8z" /><path className="body" d="M98 10h84v28H98z" /><path className="body" d="M104 38h6v41h-6z M170 38h6v41h-6z" /><path className="shine" d="M98 10h84v5H98z" /></>
        : <><path className="body" d="M112 22h56v57h-56z" /><path className="shine" d="M112 22h56v5h-56z" /><path className="screen" d="M122 34h36v14h-36z" /><path className="progress" d="M126 39h28v4h-28z" /></>}
    </svg>
  )
}

/** A real belt needs a moment to stop and to get going again. So this changes its speed step by step. */
function useBelt(svg: RefObject<SVGSVGElement | null>, stopped: boolean) {
  const speed = useRef(stopped ? 0 : 1)
  useLayoutEffect(() => {
    const parts = svg.current?.getAnimations?.({ subtree: true }).filter((part) => part instanceof CSSAnimation) ?? []
    const from = speed.current
    const to = stopped ? 0 : 1
    const set = (value: number) => {
      speed.current = value
      for (const part of parts) part.playbackRate = value
    }
    if (from === to) {
      set(to)
      return
    }
    const start = performance.now()
    let frame = requestAnimationFrame(function step(time) {
      const part = Math.min(1, Math.max(0, (time - start) / 900))
      set(from + (to - from) * part)
      if (part < 1) frame = requestAnimationFrame(step)
    })
    return () => cancelAnimationFrame(frame)
  }, [svg, stopped])
}
