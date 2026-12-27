import { useEffect, useState } from 'react';
import apiRequest from './api.js';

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

  if (!status) return <p>{message}</p>;

  return (
    <div>
      {status.locked && <p>PIN locked. Reset it to unlock.</p>}
      <button onClick={sendOtp}>{status.set ? 'Change / forgot PIN' : 'Set PIN'}</button>
      {open && (
        <form onSubmit={save}>
          <input name="otp" placeholder="Email OTP" inputMode="numeric"
            pattern="\d{6}" maxLength="6" required />
          <input name="pin" type="password" placeholder="New PIN" inputMode="numeric"
            pattern="\d{4}" maxLength="4" autoComplete="new-password" required />
          <input name="confirmPin" type="password" placeholder="Confirm PIN" inputMode="numeric"
            pattern="\d{4}" maxLength="4" autoComplete="new-password" required />
          <button>Save PIN</button>
          <button type="button" onClick={() => setOpen(false)}>Cancel</button>
        </form>
      )}
      {message && <p>{message}</p>}
    </div>
  );
}