import { useCallback, useEffect, useState } from 'react';
import apiRequest from './api.js';
import { Panel, Badge, BankCard, Modal, gradient } from './ui.jsx';
import { CashFlow } from './Charts.jsx';
import TransactionsPage from './TransactionsPage.jsx';
import BeneficiaryPage from './BeneficiaryPage.jsx';
import Cards from './Cards.jsx';

// check this against the @GetMapping in your TransactionController
const TRANSACTIONS_URL = '/api/transactions?page=0&size=200';

const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
const isCredit = (t) => /DEPOSIT|CREDIT|_IN$/.test(t.type);
const EMPTY_APPLY = { accountType: 'SAVINGS', initialDeposit: '' };
const formatDateTime = (value) => {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleString('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  });
};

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

const OVERLAYS = {
  transactions: { title: 'Deposit / Withdraw' },
  beneficiaries: { title: 'Beneficiaries' },
  cards: { title: 'Manage Cards' },
};

export default function CustomerHome({ userName, me, onNavigate }) {
  const [accounts, setAccounts] = useState([]);
  const [cards, setCards] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [error, setError] = useState('');
  const [overlay, setOverlay] = useState(null);
  const [applyForm, setApplyForm] = useState(EMPTY_APPLY);
  const [applying, setApplying] = useState(false);
  const [applyError, setApplyError] = useState('');
  const [applySuccess, setApplySuccess] = useState('');

  const refresh = useCallback(() => {
    const fail = (e) => setError(e.message);
    apiRequest('/api/accounts/me').then(setAccounts).catch(fail);
    apiRequest('/api/cards/me').then(setCards).catch(fail);
    apiRequest(TRANSACTIONS_URL).then((page) => setTransactions(page.content || [])).catch(fail);
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  function closeOverlay() {
    setOverlay(null);
    refresh();
  }

  async function handleApply(e) {
    e.preventDefault();
    const deposit = Number(applyForm.initialDeposit);
    if (Number.isNaN(deposit) || deposit < 0) {
      setApplyError('Enter a valid initial deposit.');
      return;
    }
    setApplying(true);
    setApplyError('');
    setApplySuccess('');
    try {
      await apiRequest('/api/accounts/apply', {
        method: 'POST',
        body: JSON.stringify({
          accountType: applyForm.accountType,
          initialDeposit: deposit,
        }),
      });
      setApplyForm(EMPTY_APPLY);
      setApplySuccess('Application submitted. We will review it shortly.');
      refresh();
    } catch (err) {
      setApplyError(err.message);
    } finally {
      setApplying(false);
    }
  }

  const card = cards.find((c) => ['ACTIVE', 'FROZEN'].includes(c.status));
  //const total = accounts.reduce((s, a) => s + Number(a.balance || 0), 0);
    // rejected and closed accounts are hidden
  const shownAccounts = accounts.filter((a) => !['REJECTED', 'CLOSED'].includes(a.status));
  // only approved accounts count towards the balance
  const total = shownAccounts
    .filter((a) => ['ACTIVE', 'FROZEN'].includes(a.status))
    .reduce((s, a) => s + Number(a.balance || 0), 0);
  const months = lastSixMonths(transactions);
  const current = months[5];
  const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-3 py-2 text-sm';

  const actions = [
    { key: 'deposit', label: 'Deposit / Withdraw', onClick: () => setOverlay('transactions') },
    { key: 'beneficiaries', label: 'Beneficiaries', onClick: () => setOverlay('beneficiaries') },
    //{ key: 'statements', label: 'Statements', onClick: () => onNavigate('transactions') },
    { key: 'cards', label: 'Manage Cards', onClick: () => setOverlay('cards') },
  ];

  return (
    <div className="grid gap-5 xl:grid-cols-3">
      {error && <p className="text-red-400 xl:col-span-3">{error}</p>}

      <div className="xl:col-span-2">
        <p className="text-sm text-neutral-400">Total balance</p>
        <p className="my-3 text-5xl font-light md:text-6xl">{money.format(total)}</p>
        <div className="flex flex-wrap gap-3">
          {actions.map(({ key, label, onClick }) => (
            <button key={key} type="button" onClick={onClick}
              className="rounded-xl border border-white/10 bg-white/5 px-5 py-3 text-sm hover:bg-purple-600/30">
              <span className="mr-2 text-purple-400">↗</span>{label}
            </button>
          ))}
        </div>

        {/* <div className="mt-6 grid gap-4 sm:grid-cols-2">
          {accounts.map((a) => {
            const type = a.accountType || a.type;
            const typeLabel = type === 'CURRENT' ? 'Current' : type === 'SAVINGS' ? 'Saving' : type;
            return (
              <Panel key={a.id}>
                <div className="flex justify-between text-sm text-neutral-400">
                  <span>•••• {a.accountNumber.slice(-4)}</span>
                  <Badge status={typeLabel} />
                </div>
                <p className="mt-3 text-2xl font-semibold">{money.format(a.balance || 0)}</p>
              </Panel>
            );
          })}
        </div> */}
                <div className="mt-6 grid gap-4 sm:grid-cols-2">
          {shownAccounts.map((a) => {
            const type = a.accountType || a.type;
            const typeLabel = type === 'CURRENT' ? 'Current' : type === 'SAVINGS' ? 'Savings' : type;
            return (
              <Panel key={a.id}>
                <div className="flex justify-between text-sm text-neutral-400">
                  <span>{typeLabel} •••• {a.accountNumber.slice(-4)}</span>
                  {a.status !== 'ACTIVE' && <Badge status={a.status} />}
                </div>
                <p className="mt-3 text-2xl font-semibold">{money.format(a.balance || 0)}</p>
              </Panel>
            );
          })}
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

      <Panel className="flex flex-col justify-between bg-gradient-to-br from-[#1a1228] to-[#0e0e12]">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-purple-300">New account</p>
          <h2 className="mt-2 text-xl font-semibold">Open another account</h2>
          <p className="mt-2 text-sm text-neutral-400">
            Apply for a Savings or Current account with an initial deposit.
          </p>
        </div>
        <form onSubmit={handleApply} className="mt-5 space-y-3" noValidate>
          <label className="block text-sm text-neutral-400">
            Account type
            <select
              className={`${field} mt-1`}
              value={applyForm.accountType}
              onChange={(e) => setApplyForm({ ...applyForm, accountType: e.target.value })}
            >
              <option value="SAVINGS">Savings</option>
              <option value="CURRENT">Current</option>
            </select>
          </label>
          <label className="block text-sm text-neutral-400">
            Initial deposit
            <input
              className={`${field} mt-1`}
              type="number"
              step="0.01"
              min="0"
              placeholder="0.00"
              value={applyForm.initialDeposit}
              onChange={(e) => setApplyForm({ ...applyForm, initialDeposit: e.target.value })}
              required
            />
          </label>
          {applyError && <p className="text-sm text-red-400">{applyError}</p>}
          {applySuccess && <p className="text-sm text-emerald-300">{applySuccess}</p>}
          <button
            type="submit"
            disabled={applying}
            className={`${gradient} w-full rounded-xl px-4 py-2.5 text-sm font-medium text-white disabled:opacity-50`}
          >
            {applying ? 'Applying...' : 'Apply for new account'}
          </button>
        </form>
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
                  {formatDateTime(t.createdAt)} • account {t.accountNumber.slice(-4)}
                </p>
              </div>
              <span className={isCredit(t) ? 'text-emerald-300' : 'text-neutral-100'}>
                {isCredit(t) ? '+' : '−'}{money.format(t.amount)}
              </span>
            </li>
          ))}
        </ul>
      </Panel>

      {overlay && (
        <Modal title={OVERLAYS[overlay].title} onClose={closeOverlay}>
          {overlay === 'transactions' && <TransactionsPage me={me} mode="form" />}
          {overlay === 'beneficiaries' && <BeneficiaryPage me={me} mode="form" />}
          {overlay === 'cards' && <Cards isCustomer />}
        </Modal>
      )}
    </div>
  );
}
