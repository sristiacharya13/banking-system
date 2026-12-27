import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import CardPin from './CardPin.jsx';
import Assistant from './Assistant.jsx';

export default function Cards({ isCustomer }) {
  const [cards, setCards] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [accountId, setAccountId] = useState('');
  const [message, setMessage] = useState('');

  const load = async () =>
    setCards(await apiRequest(isCustomer ? '/api/cards/me' : '/api/cards'));

  useEffect(() => {
    load().catch((e) => setMessage(e.message));
    if (isCustomer) {
      apiRequest('/api/accounts/me').then(setAccounts).catch((e) => setMessage(e.message));
    }
  }, []);

  async function send(url, method, body, done = '') {
    setMessage('');
    try {
      await apiRequest(url, { method, body: body && JSON.stringify(body) });
      setMessage(done);
      await load();
    } catch (e) {
      setMessage(e.message);
    }
  }

  const act = (c, action, method = 'PUT') => send(`/api/cards/${c.id}/${action}`, method);

  function activate(c) {
    const otp = window.prompt('Enter the OTP sent to your email:');
    if (otp) send(`/api/cards/${c.id}/activate`, 'PUT', { otp }, 'Card activated.');
  }

  function saveLimits(e, c) {
    e.preventDefault();
    const values = Object.fromEntries(new FormData(e.target));
    send(`/api/cards/${c.id}/limits`, 'PUT', values, 'Limits saved.');
  }

  return (
    <section>
      <h2>Debit Cards</h2>
      {isCustomer && <Assistant onDone={load} />}
      {isCustomer && (
        <>
          <select value={accountId} onChange={(e) => setAccountId(e.target.value)}>
            <option value="">Select account</option>
            {accounts.filter((a) => a.status === 'ACTIVE').map((a) => (
              <option key={a.id} value={a.id}>{a.accountNumber}</option>
            ))}
          </select>
          <button disabled={!accountId}
            onClick={() => send('/api/cards', 'POST', { accountId: Number(accountId) })}>
            Request card
          </button>
        </>
      )}
      {message && <p>{message}</p>}
      <ul>
        {cards.map((c) => (
          <li key={c.id}>
            {c.maskedNumber} on {c.accountNumber}: {c.status}
            {c.expiryDate && `, expires ${c.expiryDate}`}
            {c.remarks && `, ${c.remarks}`}

            {isCustomer && c.status === 'ISSUED' && (
              <>
                <button onClick={() => send(`/api/cards/${c.id}/activation-otp`, 'POST',
                  null, 'OTP sent to your email.')}>Send OTP</button>
                <button onClick={() => activate(c)}>Activate</button>
              </>
            )}
            {isCustomer && c.status === 'ACTIVE' && (
              <button onClick={() => act(c, 'freeze')}>Freeze</button>
            )}
            {isCustomer && c.status === 'FROZEN' && (
              <button onClick={() => act(c, 'unfreeze')}>Unfreeze</button>
            )}
            {isCustomer && ['ISSUED', 'ACTIVE', 'FROZEN'].includes(c.status) && (
              <button onClick={() => window.confirm('Block permanently?') && act(c, 'block')}>
                Block
              </button>
            )}
            {isCustomer && ['ISSUED', 'ACTIVE', 'FROZEN', 'BLOCKED'].includes(c.status) && (
              <button onClick={() => window.confirm('Block this card and request a new one?')
                && act(c, 'replace', 'POST')}>Replace</button>
            )}
            {isCustomer && c.status === 'ACTIVE' && (
              <form onSubmit={(e) => saveLimits(e, c)}>
                {[['atm', 'ATM', c.atmLimit, 50000], ['pos', 'Shop', c.posLimit, 100000],
                  ['online', 'Online', c.onlineLimit, 100000]].map(([name, label, value, max]) => (
                  <label key={name}>
                    {label} <input name={name} type="number" min="0" max={max}
                      defaultValue={value} required />
                  </label>
                ))}
                <button>Save limits</button>
              </form>
            )}
            {isCustomer && c.status === 'ACTIVE' && <CardPin cardId={c.id} />}
            {!isCustomer && c.status === 'REQUESTED' && (
              <>
                <button onClick={() => act(c, 'approve')}>Approve</button>
                <button onClick={() => {
                  const reason = window.prompt('Rejection reason:');
                  if (reason !== null) send(`/api/cards/${c.id}/reject`, 'PUT', { reason });
                }}>Reject</button>
              </>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}