import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import { Panel, gradient } from './ui.jsx';

const empty = { fromAccountId: '', toAccountId: '', amount: '', note: '' };
const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-4 py-3 text-sm';

export default function TransferPage() {
  const [accounts, setAccounts] = useState([]);
  const [form, setForm] = useState(empty);
  const [key, setKey] = useState(() => crypto.randomUUID());
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const load = () => apiRequest('/api/accounts/me').then(setAccounts).catch((e) => setMessage(e.message));
  useEffect(() => { load(); }, []);

  function change(e) {
    setForm({ ...form, [e.target.name]: e.target.value });
    setKey(crypto.randomUUID()); // different details mean a different payment
  }

  async function submit(e) {
    e.preventDefault();
    if (!window.confirm(`Transfer ₹${form.amount}?`)) return;
    setBusy(true);
    setMessage('');
    try {
      const result = await apiRequest('/api/transfers/self', {
        method: 'POST',
        body: JSON.stringify({ ...form, idempotencyKey: key }),
      });
      setMessage(`Transfer completed. Reference ${result.reference}`);
      setForm(empty);
      setKey(crypto.randomUUID());
      await load();
    } catch (err) {
      setMessage(err.message);
    }
    setBusy(false);
  }

  const active = accounts.filter((a) => a.status === 'ACTIVE');
  const options = (exclude) => active.filter((a) => String(a.id) !== exclude).map((a) => (
    <option key={a.id} value={a.id}>
      {a.accountType ?? 'Account'} •••• {a.accountNumber.slice(-4)} (₹{a.balance})
    </option>
  ));

  return (
    <Panel className="max-w-lg" title="Self transfer">
      {active.length < 2 ? (
        <p className="text-sm text-neutral-400">You need two active accounts for a self transfer.</p>
      ) : (
        <form onSubmit={submit} className="space-y-3">
          <select className={field} name="fromAccountId" value={form.fromAccountId} onChange={change} required>
            <option value="">From account</option>
            {options(form.toAccountId)}
          </select>
          <select className={field} name="toAccountId" value={form.toAccountId} onChange={change} required>
            <option value="">To account</option>
            {options(form.fromAccountId)}
          </select>
          <input className={field} name="amount" type="number" min="1" step="0.01"
            placeholder="Amount" value={form.amount} onChange={change} required />
          <input className={field} name="note" maxLength="100" placeholder="Note (optional)"
            value={form.note} onChange={change} />
          <button disabled={busy} className={`${gradient} w-full rounded-xl py-3 font-medium disabled:opacity-50`}>
            {busy ? 'Transferring...' : 'Transfer'}
          </button>
        </form>
      )}
      {message && <p className="mt-4 text-sm">{message}</p>}
    </Panel>
  );
}