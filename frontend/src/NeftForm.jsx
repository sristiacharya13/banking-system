import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import { Panel, Badge, gradient } from './ui.jsx';

const empty = { beneficiaryId: '', amount: '', note: '', otp: '' };
const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-4 py-3 text-sm';
const button = `${gradient} w-full rounded-xl py-3 font-medium disabled:opacity-50`;

export default function NeftForm() {
  const [payees, setPayees] = useState([]);
  const [history, setHistory] = useState([]);
  const [form, setForm] = useState(empty);
  const [key, setKey] = useState(() => crypto.randomUUID());
  const [otpSent, setOtpSent] = useState(false);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const load = () => Promise.all([
    apiRequest('/api/transfers/neft/payees').then(setPayees),
    apiRequest('/api/transfers/neft').then(setHistory),
  ]).catch((e) => setMessage(e.message));

  useEffect(() => {
    load();
    const timer = setInterval(load, 20000);
    return () => clearInterval(timer);
  }, []);

  function change(e) {
    const { name, value } = e.target;
    setForm({ ...form, [name]: value });
    if (name === 'beneficiaryId' || name === 'amount') {
      setOtpSent(false); // the OTP belongs to one payee and amount
      setKey(crypto.randomUUID());
    }
  }

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setMessage('');
    try {
      if (!otpSent) {
        await apiRequest('/api/transfers/neft/otp', {
          method: 'POST',
          body: JSON.stringify({ beneficiaryId: form.beneficiaryId, amount: form.amount }),
        });
        setOtpSent(true);
        setMessage('OTP sent to your email.');
      } else {
        const result = await apiRequest('/api/transfers/neft', {
          method: 'POST',
          body: JSON.stringify({ ...form, idempotencyKey: key }),
        });
        setMessage(`Submitted. Reference ${result.reference}`);
        setForm(empty);
        setOtpSent(false);
        setKey(crypto.randomUUID());
        await load();
      }
    } catch (err) {
      setMessage(err.message);
    }
    setBusy(false);
  }

  return (
    <div className="grid gap-5 lg:grid-cols-2">
      <Panel title="NEFT transfer">
        {payees.length === 0 ? (
          <p className="text-sm text-neutral-400">You have no approved beneficiaries.</p>
        ) : (
          <form onSubmit={submit} className="space-y-3">
            <select className={field} name="beneficiaryId" value={form.beneficiaryId} onChange={change} required>
              <option value="">Pay to</option>
              {payees.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} •••• {p.accountNumber.slice(-4)} (from •••• {p.fromAccount.slice(-4)}, ₹{p.balance})
                </option>
              ))}
            </select>
            <input className={field} name="amount" type="number" min="1" step="0.01"
              placeholder="Amount" value={form.amount} onChange={change} required />
            <input className={field} name="note" maxLength="100" placeholder="Note (optional)"
              value={form.note} onChange={change} />
            {otpSent && (
              <input className={field} name="otp" inputMode="numeric" pattern="\d{6}" maxLength="6"
                placeholder="Email OTP" value={form.otp} onChange={change} required />
            )}
            <button disabled={busy} className={button}>
              {busy ? 'Please wait...' : otpSent ? 'Confirm transfer' : 'Send OTP'}
            </button>
          </form>
        )}
        {message && <p className="mt-4 text-sm">{message}</p>}
      </Panel>

      <Panel title="Recent NEFT transfers">
        {history.length === 0 && <p className="text-sm text-neutral-500">Nothing yet.</p>}
        <ul className="divide-y divide-white/5">
          {history.map((t) => (
            <li key={t.reference} className="py-3 text-sm">
              <div className="flex justify-between">
                <span>{t.payeeName}: ₹{t.amount}</span>
                <Badge status={t.status} />
              </div>
              <p className="text-xs text-neutral-500">{t.reference} {t.failureReason}</p>
            </li>
          ))}
        </ul>
      </Panel>
    </div>
  );
}