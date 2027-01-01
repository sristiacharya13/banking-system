import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import { gradient } from './ui.jsx';

const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-3 py-2.5 text-sm';
const primary = `${gradient} rounded-xl px-5 py-2.5 text-sm font-medium text-white`;
const secondary = 'rounded-xl border border-white/15 px-4 py-2.5 text-sm hover:bg-white/10';
const digits = (length) => ({
  inputMode: 'numeric', pattern: `\\d{${length}}`, maxLength: length, required: true, className: field,
});

export default function CardPin({ cardId }) {
  const [status, setStatus] = useState(null);
  const [open, setOpen] = useState(false);
  const [message, setMessage] = useState('');
  const url = `/api/cards/${cardId}/pin`;

  const load = () => apiRequest(url).then(setStatus).catch((e) => setMessage(e.message));

  useEffect(() => { load(); }, [cardId]);

  async function sendOtp() {
    setOpen(true);
    try {
      await apiRequest(`${url}/otp`, { method: 'POST' });
      setMessage('OTP sent to your email.');
    } catch (e) {
      setMessage(e.message);
    }
  }

  async function save(e) {
    e.preventDefault();
    const body = JSON.stringify(Object.fromEntries(new FormData(e.target)));
    try {
      await apiRequest(url, { method: 'PUT', body });
      setOpen(false);
      setMessage('PIN saved.');
      await load();
    } catch (err) {
      setMessage(err.message);
    }
  }

  if (!status) return <p className="text-sm">{message}</p>;

  return (
    <div className="space-y-3">
      {status.locked && <p className="text-sm text-red-300">PIN locked. Reset it to unlock.</p>}
      {!open && (
        <button className={secondary} onClick={sendOtp}>
          {status.set ? 'Change / forgot PIN' : 'Set PIN'}
        </button>
      )}
      {open && (
        <form onSubmit={save} className="space-y-3">
          <input name="otp" placeholder="Email OTP" {...digits(6)} />
          <input name="pin" type="password" placeholder="New PIN" autoComplete="new-password" {...digits(4)} />
          <input name="confirmPin" type="password" placeholder="Confirm PIN" autoComplete="new-password" {...digits(4)} />
          <div className="flex gap-3">
            <button className={primary}>Save PIN</button>
            <button type="button" className={secondary} onClick={() => setOpen(false)}>Cancel</button>
          </div>
        </form>
      )}
      {message && <p className="text-sm text-purple-300">{message}</p>}
    </div>
  );
}