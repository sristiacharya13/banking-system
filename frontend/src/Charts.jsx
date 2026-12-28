export function CashFlow({ months }) {
  const max = Math.max(1, ...months.flatMap((m) => [m.in, m.out]));
  return (
    <div>
      <div className="flex h-44 items-end gap-3">
        {months.map((m) => (
          <div key={m.key} className="flex h-full flex-1 flex-col items-center justify-end gap-2">
            <div className="flex h-full w-full items-end justify-center gap-1">
              <div title={`In ₹${m.in.toLocaleString('en-IN')}`} style={{ height: `${(m.in / max) * 100}%` }}
                className="w-3 rounded-t-md bg-purple-500" />
              <div title={`Out ₹${m.out.toLocaleString('en-IN')}`} style={{ height: `${(m.out / max) * 100}%` }}
                className="w-3 rounded-t-md bg-neutral-600" />
            </div>
            <span className="text-xs text-neutral-500">{m.label}</span>
          </div>
        ))}
      </div>
      <p className="mt-3 text-xs text-neutral-400">
        <span className="text-purple-400">■</span> Money in <span className="ml-3 text-neutral-500">■</span> Money out
      </p>
    </div>
  );
}

export function Donut({ parts }) {
  const colors = ['#a855f7', '#e879f9', '#6366f1', '#38bdf8'];
  const total = parts.reduce((s, p) => s + p.value, 0);
  if (!total) return <p className="text-sm text-neutral-500">No balance to show yet.</p>;
  let start = 0;
  return (
    <div className="flex items-center gap-6">
      <svg viewBox="0 0 42 42" className="h-36 w-36 shrink-0 -rotate-90">
        {parts.map((p, i) => {
          const share = (p.value / total) * 100;
          const offset = -start;
          start += share;
          return (
            <circle key={p.label} cx="21" cy="21" r="16" fill="none" strokeWidth="6" pathLength="100"
              stroke={colors[i % colors.length]} strokeDasharray={`${share} ${100 - share}`}
              strokeDashoffset={offset} />
          );
        })}
      </svg>
      <ul className="space-y-2 text-sm">
        {parts.map((p, i) => (
          <li key={p.label}>
            <span style={{ color: colors[i % colors.length] }}>● </span>
            {p.label}: {Math.round((p.value / total) * 100)}%
          </li>
        ))}
      </ul>
    </div>
  );
}