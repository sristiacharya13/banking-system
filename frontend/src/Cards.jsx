import { useEffect, useState } from 'react';
import apiRequest from './api.js';
import CardPin from './CardPin.jsx';
import { Panel, Badge, BankCard, gradient } from './ui.jsx';

const primary = `${gradient} rounded-xl px-5 py-2.5 text-sm font-medium text-white disabled:opacity-50`;
const secondary = 'rounded-xl border border-white/15 px-4 py-2.5 text-sm hover:bg-white/10 disabled:opacity-50';
const danger = 'rounded-xl border border-red-500/40 px-4 py-2.5 text-sm text-red-300 hover:bg-red-500/10';
const field = 'w-full rounded-xl border border-white/10 bg-neutral-900 px-3 py-2.5 text-sm';

const formatDate = (value) => value
  ? new Date(`${value}T00:00:00`).toLocaleDateString('en-IN', { day: 'numeric', month: 'long', year: 'numeric' })
  : 'Not issued yet';

const ORDER = ['ACTIVE', 'REQUESTED', 'ISSUED', 'FROZEN'];
const HIDDEN = '•••• •••• •••• ••••';

export default function Cards({ isCustomer, userName }) {
  const [cards, setCards] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [accountId, setAccountId] = useState('');
  const [selectedId, setSelectedId] = useState(null);
  const [message, setMessage] = useState('');
  const [visible, setVisible]=useState({});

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
      await load();
      setMessage(done);
      return true;
    } catch (e) {
      setMessage(e.message);
      return false;
    }
  }

  function open(id) {
    setMessage('');
    setSelectedId(id);
  }

  const isClosed = (c) => ['BLOCKED', 'REJECTED'].includes(c.status);
  const openCards = cards.filter((c) => !isClosed(c)).sort((a,b)=>ORDER.indexOf(a.status) - ORDER.indexOf(b.status));
  const closedCards = cards.filter(isClosed);
  const eligible = accounts.filter((a) =>
    a.status === 'ACTIVE' && !openCards.some((c) => c.accountNumber === a.accountNumber));
  const selected = cards.find((c) => c.id === selectedId);

  async function request() {
    if (await send('/api/cards', 'POST', { accountId: Number(accountId) },
      'Request sent for approval.')) setAccountId('');
  }

  function reject(c) {
    const reason = window.prompt('Rejection reason:');
    if (reason !== null) send(`/api/cards/${c.id}/reject`, 'PUT', { reason }, 'Card rejected.');
  }

  const tile = (c) => (
    <div key={c.id} className="rounded-2xl border border-white/10 bg-[#0e0e12] p-5">
      <div className="flex items-center justify-between">
        <span className="font-mono tracking-widest">•••• {visible[c.id] ? c.maskedNumber.slice(-4) : '••••'}</span>
            <button type="button" className="text-xs text-purple-400" aria-pressed={!!visible[c.id]}
            onClick={() => setVisible({ ...visible, [c.id]: !visible[c.id] })}>
            {visible[c.id] ? 'Hide' : 'Show'}
          </button>
        <Badge status={c.status} />
      </div>
      <p className="mt-3 text-sm text-neutral-400">Account •••• {c.accountNumber.slice(-4)}</p>
      <p className="text-sm text-neutral-400">Expires on: {formatDate(c.expiryDate)}</p>
      {c.remarks && <p className="text-sm text-red-300">{c.remarks}</p>}
      <div className="mt-4 flex gap-2">
        {isCustomer && <button className={primary} onClick={() => open(c.id)}>View</button>}
        {!isCustomer && c.status === 'REQUESTED' && (
          <>
            <button className={primary}
              onClick={() => send(`/api/cards/${c.id}/approve`, 'PUT', null, 'Card approved.')}>
              Approve
            </button>
            <button className={danger} onClick={() => reject(c)}>Reject</button>
          </>
        )}
      </div>
    </div>
  );

  const grid = (list) => <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">{list.map(tile)}</div>;

  return (
    <div className="space-y-6">
      {isCustomer && (
        <Panel title="Request a new card">
          {eligible.length === 0 ? (
            <p className="text-sm text-neutral-400">
              All your active accounts already have a card or a pending request.
            </p>
          ) : (
            <div className="flex max-w-lg flex-wrap gap-3">
              <select className={`${field} flex-1`} value={accountId}
                onChange={(e) => setAccountId(e.target.value)}>
                <option value="">Select account</option>
                {eligible.map((a) => (
                  <option key={a.id} value={a.id}>•••• {a.accountNumber.slice(-4)}</option>
                ))}
              </select>
              <button className={primary} disabled={!accountId} onClick={request}>Request card</button>
            </div>
          )}
        </Panel>
      )}

      {message && !selected && <p className="text-sm">{message}</p>}

      <h2 className="text-lg font-semibold">{isCustomer ? 'My cards' : 'Cards and requests'}</h2>
      {openCards.length === 0 ? <p className="text-sm text-neutral-500">No cards yet.</p> : grid(openCards)}

      {closedCards.length > 0 && (
        <>
          <h2 className="text-lg font-semibold text-neutral-400">Archived cards</h2>
          {grid(closedCards)}
        </>
      )}

      {selected && (
        <CardDetails card={selected} userName={userName} send={send} message={message}
          onClose={() => open(null)} />
      )}
    </div>
  );
}

function CardDetails({ card: c, userName, send, message, onClose }) {
  const [otpSent, setOtpSent] = useState(false);
  const [otp, setOtp] = useState('');
  const [showNumber, setShowNumber] = useState(false);
  const url = `/api/cards/${c.id}`;
  const is = (...statuses) => statuses.includes(c.status);

  useEffect(() => {
    const escape = (e) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', escape);
    return () => window.removeEventListener('keydown', escape);
  }, []);

  async function sendOtp() {
    if (await send(`${url}/activation-otp`, 'POST', null, 'OTP sent to your email.')) setOtpSent(true);
  }

  function activate(e) {
    e.preventDefault();
    send(`${url}/activate`, 'PUT', { otp }, 'Card activated.');
  }

  function saveLimits(e) {
    e.preventDefault();
    send(`${url}/limits`, 'PUT', Object.fromEntries(new FormData(e.target)), 'Limits saved.');
  }

  const look = is('FROZEN') ? 'saturate-50 brightness-110 hue-rotate-[280deg]'
    : is('BLOCKED', 'REJECTED') ? 'grayscale opacity-60' : '';

  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/80 p-4" onClick={onClose}>
      <div role="dialog" aria-modal="true" onClick={(e) => e.stopPropagation()}
        className="max-h-[90vh] w-full max-w-lg overflow-y-auto no-scrollbar rounded-2xl border border-white/10 bg-[#0e0e12] p-6">
        <div className="mb-5 flex items-center justify-between">
          <Badge status={c.status} />
          <button aria-label="Close" onClick={onClose}>✕</button>
        </div>

        <div className={look}>
          <BankCard number={showNumber ? c.maskedNumber : HIDDEN} name={userName} expiry={c.expiryDate} float={false}/>
        </div>
                <div className="mt-3 text-center">
          <button type="button" className="text-sm text-purple-400" onClick={() => setShowNumber(!showNumber)}>
            {showNumber ? 'Hide card number' : 'Show card number'}
          </button>
        </div>
        <p className="mt-6 text-center text-sm text-neutral-400">
          Account •••• {c.accountNumber.slice(-4)} · Expires on {formatDate(c.expiryDate)}
        </p>
        {message && <p className="mt-3 text-center text-sm text-purple-300">{message}</p>}

        {is('REQUESTED') && <p className="mt-5 text-sm">Waiting for the bank's approval.</p>}

        {is('ISSUED') && (
          <div className="mt-5 space-y-3">
            <button className={secondary} onClick={sendOtp}>Send activation OTP</button>
            {otpSent && (
              <form onSubmit={activate} className="flex gap-2">
                <input className={field} value={otp} onChange={(e) => setOtp(e.target.value)}
                  placeholder="Email OTP" inputMode="numeric" pattern="\d{6}" maxLength="6" required />
                <button className={primary}>Activate</button>
              </form>
            )}
          </div>
        )}

        <div className="mt-5 flex flex-wrap justify-center gap-3">
          {is('ACTIVE') && (
            <button className={secondary}
              onClick={() => send(`${url}/freeze`, 'PUT', null, 'Card frozen.')}>Freeze</button>
          )}
          {is('FROZEN') && (
            <button className={primary}
              onClick={() => send(`${url}/unfreeze`, 'PUT', null, 'Card unfrozen.')}>Unfreeze</button>
          )}
          {is('ISSUED', 'ACTIVE', 'FROZEN', 'BLOCKED') && (
            <button className={secondary} onClick={() => window.confirm('Block this card and request a new one?')
              && send(`${url}/replace`, 'POST', null, 'New card requested.')}>Replace</button>
          )}
          {is('ISSUED', 'ACTIVE', 'FROZEN') && (
            <button className={danger} onClick={() => window.confirm('Block this card permanently?')
              && send(`${url}/block`, 'PUT', null, 'Card blocked.')}>Block</button>
          )}
        </div>

        {is('ACTIVE') && (
          <>
            <h3 className="mb-3 mt-6 border-t border-white/10 pt-5 font-semibold">Daily limits (₹)</h3>
            <form key={`${c.atmLimit}-${c.posLimit}-${c.onlineLimit}`} onSubmit={saveLimits}
              className="grid gap-3 sm:grid-cols-3">
              {[['atm', 'ATM', c.atmLimit, 50000], ['pos', 'Shop', c.posLimit, 100000],
                ['online', 'Online', c.onlineLimit, 100000]].map(([name, label, value, max]) => (
                <label key={name} className="text-xs text-neutral-400">
                  {label}
                  <input className={`${field} mt-1 text-white`} name={name} type="number"
                    min="0" max={max} defaultValue={value} required />
                </label>
              ))}
              <button className={`${primary} sm:col-span-3`}>Save limits</button>
            </form>

            <h3 className="mb-3 mt-6 border-t border-white/10 pt-5 font-semibold">Card PIN</h3>
            <CardPin cardId={c.id} />
          </>
        )}
      </div>
    </div>
  );
}