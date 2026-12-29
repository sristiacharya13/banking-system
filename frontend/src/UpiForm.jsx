import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import { Panel, Badge, gradient } from './ui.jsx';

const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-4 py-3 text-sm';
const button = `${gradient} w-full rounded-xl py-3 font-medium disabled:opacity-50`;
const digits = { type: 'password', inputMode: 'numeric', pattern: '\\d{6}', maxLength: 6,
  autoComplete: 'new-password', required: true };

const values = (e) => Object.fromEntries(new FormData(e.target));

export default function UpiForm() {
  const [profile, setProfile] = useState(null);
  const [accounts, setAccounts] = useState([]);
  const [history, setHistory] = useState([]);
  const [vpa, setVpa] = useState('');
  const [payee, setPayee] = useState(null);
  const [pinForm, setPinForm] = useState(false);
  const [key, setKey] = useState(() => crypto.randomUUID());
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const load = () => Promise.all([
    apiRequest('/api/transfers/upi/me').then(setProfile),
    apiRequest('/api/transfers/upi').then(setHistory),
    apiRequest('/api/accounts/me').then(setAccounts),
  ]).catch((e) => setMessage(e.message));

  useEffect(() => { load(); }, []);

  async function run(action) {
    setBusy(true);
    setMessage('');
    try {
      await action();
    } catch (err) {
      setMessage(err.message);
      await apiRequest('/api/transfers/upi/me').then(setProfile).catch(() => {});
    }
    setBusy(false);
  }

  const send = (url, method, body) =>
    apiRequest(url, { method, body: body && JSON.stringify(body) });

  function createId(e) {
    e.preventDefault();
    const body = values(e);
    run(async () => setProfile(await send('/api/transfers/upi/id', 'POST', body)));
  }

  function startPin() {
    run(async () => {
      await send('/api/transfers/upi/pin/otp', 'POST');
      setPinForm(true);
      setMessage('OTP sent to your email.');
    });
  }

  function savePin(e) {
    e.preventDefault();
    const body = values(e);
    run(async () => {
      setProfile(await send('/api/transfers/upi/pin', 'PUT', body));
      setPinForm(false);
      setMessage('UPI PIN saved.');
    });
  }

  function verify(e) {
    e.preventDefault();
    run(async () => {
      setPayee(await apiRequest(`/api/transfers/upi/lookup?vpa=${encodeURIComponent(vpa)}`));
      setKey(crypto.randomUUID());
    });
  }

  function pay(e) {
    e.preventDefault();
    const form = e.target;
    const body = { ...values(e), vpa: payee.vpa, idempotencyKey: key };
    run(async () => {
      try {
        const result = await send('/api/transfers/upi/pay', 'POST', body);
        setPayee(null);
        setVpa('');
        setMessage(`Paid. Reference ${result.reference}`);
        await load();
      } finally {
        if (form.pin) form.pin.value = '';
      }
    });
  }

  if (!profile) return <p>{message || 'Loading...'}</p>;

  if (!profile.vpa) {
    return (
      <Panel title="Create your UPI ID" className="max-w-lg">
        <form onSubmit={createId} className="space-y-3">
          <input className={field} name="handle" placeholder="Name, e.g. test (adds @credora)"
            pattern="[a-zA-Z0-9._\-]{3,30}" required />
          <select className={field} name="accountId" required>
            <option value="">Linked account</option>
            {accounts.filter((a) => a.status === 'ACTIVE').map((a) => (
              <option key={a.id} value={a.id}>•••• {a.accountNumber.slice(-4)}</option>
            ))}
          </select>
          <button disabled={busy} className={button}>Create UPI ID</button>
        </form>
        {message && <p className="mt-4 text-sm">{message}</p>}
      </Panel>
    );
  }

  return (
    <div className="grid gap-5 lg:grid-cols-2">
      <Panel title="Pay with UPI" action={
        <button className="text-sm text-purple-400" onClick={startPin} disabled={busy}>
          {profile.pinSet ? 'Reset PIN' : 'Set PIN'}
        </button>
      }>
        <p className="mb-4 text-sm text-neutral-400">
          Your UPI ID: {profile.vpa}
          {profile.pinLocked && <span className="ml-2 text-red-300">PIN locked</span>}
        </p>

        {pinForm ? (
          <form onSubmit={savePin} className="space-y-3">
            <input className={field} name="otp" placeholder="Email OTP" inputMode="numeric"
              pattern="\d{6}" maxLength="6" required />
            <input className={field} name="pin" placeholder="New 6-digit PIN" {...digits} />
            <input className={field} name="confirmPin" placeholder="Confirm PIN" {...digits} />
            <button disabled={busy} className={button}>Save PIN</button>
            <button type="button" className="w-full text-sm" onClick={() => setPinForm(false)}>Cancel</button>
          </form>
        ) : !profile.pinSet ? (
          <p className="text-sm">Set your UPI PIN to start paying.</p>
        ) : (
          <>
            <form onSubmit={verify} className="flex gap-2">
              <input className={field} placeholder="Pay to UPI ID" value={vpa} required
                onChange={(e) => { setVpa(e.target.value); setPayee(null); }} />
              <button disabled={busy} className="rounded-xl bg-white/10 px-4 text-sm">Verify</button>
            </form>
            {payee && (
              <form onSubmit={pay} className="mt-4 space-y-3">
                <p className="font-medium text-emerald-300">Paying {payee.name}</p>
                <input className={field} name="amount" type="number" min="1" max="100000"
                  step="0.01" placeholder="Amount" required onChange={() => setKey(crypto.randomUUID())} />
                <input className={field} name="note" maxLength="100" placeholder="Note (optional)" />
                <input className={field} name="pin" placeholder="UPI PIN" {...digits} />
                <button disabled={busy} className={button}>{busy ? 'Paying...' : 'Pay'}</button>
              </form>
            )}
          </>
        )}
        {message && <p className="mt-4 text-sm">{message}</p>}
      </Panel>

      <Panel title="Recent UPI payments">
        {history.length === 0 && <p className="text-sm text-neutral-500">Nothing yet.</p>}
        <ul className="divide-y divide-white/5">
          {history.map((t) => (
            <li key={t.reference} className="py-3 text-sm">
              <div className="flex justify-between">
                <span>{t.payeeName}: ₹{t.amount}</span>
                <Badge status={t.status} />
              </div>
              <p className="text-xs text-neutral-500">{t.payeeVpa}</p>
            </li>
          ))}
        </ul>
      </Panel>
    </div>
  );
}