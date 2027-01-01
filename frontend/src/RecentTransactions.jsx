import { useState } from 'react';
import { Panel } from './ui.jsx';

const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
const isCredit = (t) => /DEPOSIT|CREDIT|_IN$/.test(t.type);
const field = 'rounded-xl border border-white/10 bg-neutral-900 px-3 py-2 text-sm text-white [color-scheme:dark]';
const EMPTY = { search: '', direction: 'ALL', account: 'ALL', from: '', to: '' };

const formatDateTime = (value) => new Date(value).toLocaleString('en-IN', {
  day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: true,
});

export default function RecentTransactions({ transactions, onViewAll }) {
  const [filters, setFilters] = useState(EMPTY);
  const [limit, setLimit] = useState(5);

  function set(name, value) {
    setFilters({ ...filters, [name]: value });
    setLimit(5);
  }

  const accounts = [...new Set(transactions.map((t) => t.accountNumber))];
  const query = filters.search.trim().toLowerCase();

  const matches = transactions.filter((t) => {
    const day = t.createdAt.slice(0, 10);
    const text = `${t.description ?? ''} ${t.transactionNumber} ${t.accountNumber} ${t.amount} ${t.type}`;
    return (!query || text.toLowerCase().includes(query))
      && (filters.direction === 'ALL' || isCredit(t) === (filters.direction === 'IN'))
      && (filters.account === 'ALL' || t.accountNumber === filters.account)
      && (!filters.from || day >= filters.from)
      && (!filters.to || day <= filters.to);
  });

  const filtered = JSON.stringify(filters) !== JSON.stringify(EMPTY);

  return (
    <Panel title="Recent transactions" className="xl:col-span-3"
      action={<button className="text-sm text-purple-400" onClick={onViewAll}>View all</button>}>
      <div className="mb-4 flex flex-wrap items-center gap-3">
        <input className={`${field} min-w-48 flex-1`} placeholder="Search description, amount or reference"
          aria-label="Search transactions" value={filters.search}
          onChange={(e) => set('search', e.target.value)} />
        <select className={field} aria-label="Direction" value={filters.direction}
          onChange={(e) => set('direction', e.target.value)}>
          <option value="ALL">All types</option>
          <option value="IN">Money in</option>
          <option value="OUT">Money out</option>
        </select>
        <select className={field} aria-label="Account" value={filters.account}
          onChange={(e) => set('account', e.target.value)}>
          <option value="ALL">All accounts</option>
          {accounts.map((a) => <option key={a} value={a}>•••• {a.slice(-4)}</option>)}
        </select>
        <label className="text-xs text-neutral-400">
          From <input type="date" className={field} value={filters.from} max={filters.to || undefined}
            onChange={(e) => set('from', e.target.value)} />
        </label>
        <label className="text-xs text-neutral-400">
          To <input type="date" className={field} value={filters.to} min={filters.from || undefined}
            onChange={(e) => set('to', e.target.value)} />
        </label>
        {filtered && (
          <button className="text-sm text-purple-400" onClick={() => { setFilters(EMPTY); setLimit(5); }}>
            Clear
          </button>
        )}
      </div>

      {matches.length === 0 && (
        <p className="text-sm text-neutral-500">
          {filtered ? 'No transactions match these filters.' : 'No transactions yet.'}
        </p>
      )}

      <ul className="divide-y divide-white/5">
        {matches.slice(0, limit).map((t) => (
          <li key={t.transactionNumber} className="flex items-center justify-between gap-3 py-3">
            <div>
              <p className="text-sm font-medium">{t.description || t.type}</p>
              <p className="text-xs text-neutral-500">
                {formatDateTime(t.createdAt)} • account {t.accountNumber.slice(-4)}
              </p>
            </div>
            <span className={isCredit(t) ? 'text-emerald-300' : 'text-red-300'}>
              {isCredit(t) ? '+' : '−'}{money.format(t.amount)}
            </span>
          </li>
        ))}
      </ul>

      {matches.length > limit && (
        <button className="mt-3 text-sm text-purple-400" onClick={() => setLimit(limit + 10)}>
          Show more ({matches.length - limit} left)
        </button>
      )}
    </Panel>
  );
}