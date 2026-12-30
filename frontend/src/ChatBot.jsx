import { useEffect, useRef, useState } from 'react';
import apiRequest from './api.js';
import { gradient } from './ui.jsx';

const suggestions = ['Show my cards', 'Freeze my card', 'Show pending beneficiaries', 'What is my balance?'];

function HashChatIcon() {
  return (
    <svg className="h-8 w-8 text-purple-400" viewBox="0 0 32 32" fill="none" stroke="currentColor"
      strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M6 5h20a3 3 0 013 3v13a3 3 0 01-3 3H13l-7 5v-5a3 3 0 01-3-3V8a3 3 0 013-3z" />
      {['M14 9.5l-2 10', 'M20 9.5l-2 10', 'M11 12.5h11', 'M10 16.5h11'].map((d, i) => (
        <path key={d} d={d} pathLength="1" className="hash-line" style={{ animationDelay: `${i * 0.15}s` }} />
      ))}
    </svg>
  );
}

function PaperPlaneIcon() {
  return (
    <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor"
      strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="m22 2-7 20-4-9-9-4Z" />
      <path d="M22 2 11 13" />
    </svg>
  );
}

export default function ChatBot({ onDone }) {
  const [open, setOpen] = useState(false);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [messages, setMessages] = useState([
    { from: 'bot', text: 'Ask me about your cards, beneficiaries, balance or transactions.' },
  ]);
  const end = useRef(null);
  const greeted=useRef(false);

  useEffect(() => {
    end.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, busy, open]);

  const add = (from, text, actions = []) =>
    setMessages((list) => [
      // older buttons are removed, so only the latest ones can be clicked
      ...list.map((m) => ({ ...m, actions: [] })),
      { from, text, actions },
    ]);

  async function ask(question) {
    if (!question.trim() || busy) return;
    add('user', question);
    setInput('');
    setBusy(true);
    try {
      const data = await apiRequest('/api/assistant', {
        method: 'POST',
        body: JSON.stringify({ question }),
      });
      //add('bot', data.answer, data.actions || []);
      let text=data.answer;
      if(greeted.current){
        text=text.replace(/^Hi [^\n]*,\n\n/, '');
      } else if(text.startsWith('Hi')){
        greeted.current=true;
      }
      add('bot',text,data.actions || []);
    } catch (e) {
      add('bot', e.message);
    }
    setBusy(false);
  }

  async function confirm(action) {
    if (action.warning && !window.confirm(action.warning)) return;
    setBusy(true);
    try {
      await apiRequest(action.url, {
        method: action.method,
        body: action.body ? JSON.stringify(action.body) : undefined,
      });
      add('bot', `Done: ${action.label}.`);
      onDone?.();
    } catch (e) {
      add('bot', e.message);
    }
    setBusy(false);
  }

  return (
    <div className="fixed bottom-24 left-5 z-50 flex flex-col items-start gap-3 md:left-24"
      onKeyDown={(e) => e.key === 'Escape' && setOpen(false)}>
      {open && (
        <div className="flex h-[32rem] max-h-[calc(100vh-13rem)] w-[calc(100vw-2.5rem)] flex-col overflow-hidden rounded-2xl border border-white/10 bg-[#0e0e12] text-neutral-100 shadow-2xl sm:w-96">
          <div className={`${gradient} flex items-center justify-between px-4 py-3`}>
            <span className="font-semibold">Credora Assistant</span>
            <button aria-label="Close chat" onClick={() => setOpen(false)}>✕</button>
          </div>

          <div className="flex-1 space-y-3 overflow-y-auto no-scrollbar p-4 text-sm">
            {messages.map((m, i) => (
              <div key={i} className={m.from === 'user' ? 'text-right' : ''}>
                <p className={`inline-block max-w-[85%] whitespace-pre-line rounded-2xl px-4 py-2 text-left ${
                  m.from === 'user' ? 'bg-purple-600' : 'bg-white/10'}`}>
                  {m.text}
                </p>
                {m.actions?.length > 0 && (
                  <div className="mt-2 flex flex-wrap gap-2">
                    {m.actions.map((a) => (
                      <button key={a.label} disabled={busy} onClick={() => confirm(a)}
                        className="rounded-full border border-purple-400 px-3 py-1.5 text-xs hover:bg-purple-600/30 disabled:opacity-50">
                        {a.label}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ))}
            {busy && <p className="text-neutral-500">Thinking...</p>}
            <div ref={end} />
          </div>

          <div className="flex gap-2 overflow-x-auto no-scrollbar px-3 pb-2">
            {suggestions.map((s) => (
              <button key={s} disabled={busy} onClick={() => ask(s)}
                className="whitespace-nowrap rounded-full bg-white/5 px-3 py-1.5 text-xs hover:bg-white/10">
                {s}
              </button>
            ))}
          </div>

          <form className="flex gap-2 border-t border-white/10 p-3"
            onSubmit={(e) => { e.preventDefault(); ask(input); }}>
            <input autoFocus value={input} maxLength={300} placeholder="Type your question"
              onChange={(e) => setInput(e.target.value)}
              className="min-w-0 flex-1 rounded-xl border border-white/10 bg-neutral-900 px-3 py-2 text-sm" />
            <button type="submit" disabled={busy} aria-label="Send message"
              className={`${gradient} flex items-center justify-center rounded-xl px-3.5 py-2 text-white disabled:opacity-50`}>
              <PaperPlaneIcon />
            </button>
          </form>
        </div>
      )}

      <button aria-label="Open banking assistant" onClick={() => setOpen(!open)}
        className={`${open ? '' : 'chat-pop '}flex h-16 w-16 items-center justify-center rounded-full border border-purple-400/50 bg-[#15151b] shadow-lg shadow-purple-900/50 transition hover:scale-110`}>
        <HashChatIcon />
      </button>
    </div>
  );
}