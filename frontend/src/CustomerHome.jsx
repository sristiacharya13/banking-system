import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import { Panel, Badge, BankCard } from './ui.jsx';
import { CashFlow, Donut } from './Charts.jsx';

// check this against the @GetMapping in your TransactionController
const TRANSACTIONS_URL = '/api/transactions?page=0&size=200';

const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
const isCredit = (t) => /DEPOSIT|CREDIT|_IN$/.test(t.type);

function lastSixMonths(transactions) {
  const now = new Date();
  return Array.from({ length: 6 }, (_, i) => {
    const d = new Date(now.getFullYear(), now.getMonth() - 5 + i, 1);
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
    const rows = transactions.filter((t) => t.createdAt.startsWith(key));
    const sum = (list) => list.reduce((s, t) => s + Number(t.amount), 0);
    return {
      key,
      label: d.toLocaleString('en', { month: 'short' }),
      in: sum(rows.filter(isCredit)),
      out: sum(rows.filter((t) => !isCredit(t))),
    };
  });
}

export default function CustomerHome({ userName, onNavigate }) {
  const [accounts, setAccounts] = useState([]);
  const [cards, setCards] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    const fail = (e) => setError(e.message);
    apiRequest('/api/accounts/me').then(setAccounts).catch(fail);
    apiRequest('/api/cards/me').then(setCards).catch(fail);
    apiRequest(TRANSACTIONS_URL).then((page) => setTransactions(page.content || [])).catch(fail);
  }, []);

  const card = cards.find((c) => ['ACTIVE', 'FROZEN'].includes(c.status));
  const total = accounts.reduce((s, a) => s + Number(a.balance || 0), 0);
  const months = lastSixMonths(transactions);
  const current = months[5];
  const parts = accounts.map((a) => ({
    label: `${a.type} ${a.accountNumber.slice(-4)}`,
    value: Number(a.balance || 0),
  }));

  return (
    <div className="grid gap-5 xl:grid-cols-3">
      {error && <p className="text-red-400 xl:col-span-3">{error}</p>}

      <div className="xl:col-span-2">
        <p className="text-sm text-neutral-400">Total balance</p>
        <p className="my-3 text-5xl font-light md:text-6xl">{money.format(total)}</p>
        <div className="flex flex-wrap gap-3">
          {[['beneficiaries', 'Beneficiaries'], ['transactions', 'Statements'], ['cards', 'Manage cards']]
            .map(([view, label]) => (
              <button key={view} onClick={() => onNavigate(view)}
                className="rounded-xl border border-white/10 bg-white/5 px-5 py-3 text-sm hover:bg-purple-600/30">
                <span className="mr-2 text-purple-400">↗</span>{label}
              </button>
            ))}
        </div>

        <div className="mt-6 grid gap-4 sm:grid-cols-2">
          {accounts.map((a) => (
            <Panel key={a.id}>
              <div className="flex justify-between text-sm text-neutral-400">
                <span>{a.type} •••• {a.accountNumber.slice(-4)}</span>
                <Badge status={a.status} />
              </div>
              <p className="mt-3 text-2xl font-semibold">{money.format(a.balance || 0)}</p>
            </Panel>
          ))}
        </div>
      </div>

      <div className="flex flex-col justify-center">
        {card ? (
          <BankCard number={card.maskedNumber} name={userName} expiry={card.expiryDate} />
        ) : (
          <Panel><p className="text-sm text-neutral-400">No active card yet.</p></Panel>
        )}
      </div>

      <Panel title="Cash flow, last 6 months" className="xl:col-span-2">
        <p className="mb-4 text-sm">
          This month: <span className="text-emerald-300">+{money.format(current.in)}</span>
          <span className="ml-4 text-red-300">−{money.format(current.out)}</span>
        </p>
        <CashFlow months={months} />
      </Panel>

      <Panel title="Balance split">
        <Donut parts={parts} />
      </Panel>

      <Panel title="Recent transactions" className="xl:col-span-3"
        action={<button className="text-sm text-purple-400" onClick={() => onNavigate('transactions')}>View all</button>}>
        {transactions.length === 0 && <p className="text-sm text-neutral-500">No transactions yet.</p>}
        <ul className="divide-y divide-white/5">
          {transactions.slice(0, 5).map((t) => (
            <li key={t.transactionNumber} className="flex items-center justify-between gap-3 py-3">
              <div>
                <p className="text-sm font-medium">{t.description || t.type}</p>
                <p className="text-xs text-neutral-500">
                  {new Date(t.createdAt).toLocaleString('en-IN')} • account {t.accountNumber.slice(-4)}
                </p>
              </div>
              <span className={isCredit(t) ? 'text-emerald-300' : 'text-neutral-100'}>
                {isCredit(t) ? '+' : '−'}{money.format(t.amount)}
              </span>
            </li>
          ))}
        </ul>
      </Panel>
    </div>
  );
}