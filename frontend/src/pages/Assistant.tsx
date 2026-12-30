import { useEffect, useRef, useState, type FormEvent } from 'react';
import { Plus, SendHorizontal, Trash2 } from 'lucide-react';
import {
  askAssistant,
  deleteConversation,
  getConversationMessages,
  getConversations,
  startConversation,
} from '../api/bankit';
import { ApiError } from '../api/client';
import ConfirmDialog from '../components/ConfirmDialog';
import PageHeader from '../components/PageHeader';
import { ErrorMessage, FormError, Loading } from '../components/States';
import type { ChatMessage, Conversation } from '../types';
import { formatDateTime } from '../utils/format';

const examples = [
  'What is my balance?',
  'How much did I spend this month?',
  'Show my last five transactions',
  'Do I have any security alerts?',
];

export default function Assistant() {
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [openId, setOpenId] = useState(''); // empty means a new chat, it is created with the first question
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [question, setQuestion] = useState('');
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [waiting, setWaiting] = useState(false);
  const [error, setError] = useState('');
  const [confirmDelete, setConfirmDelete] = useState(false);
  const chatBox = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLInputElement>(null);

  useEffect(() => {
    openLatest();
  }, []);

  // always show the newest message
  useEffect(() => {
    chatBox.current?.scrollTo({ top: chatBox.current.scrollHeight });
  }, [messages, waiting]);

  async function openLatest() {
    await load(async () => {
      const list = await getConversations();
      setConversations(list);
      await show(list[0]?.conversationId ?? '');
    });
  }

  async function show(id: string) {
    setOpenId(id);
    setMessages(id ? await getConversationMessages(id) : []);
  }

  async function load(action: () => Promise<void>) {
    setLoading(true);
    setLoadError('');
    setError('');
    try {
      await action();
    } catch (problem) {
      setLoadError((problem as Error).message);
    }
    setLoading(false);
  }

  function newChat() {
    setOpenId('');
    setMessages([]);
    setLoadError('');
    setError('');
    input.current?.focus();
  }

  async function ask(text: string) {
    const message = text.trim();
    if (!message || waiting) return;

    const before = messages;
    setMessages([...before, { role: 'user', text: message }]);
    setQuestion('');
    setError('');
    setWaiting(true);

    try {
      let id = openId;
      if (!id) {
        const started = await startConversation();
        id = started.conversationId;
        setOpenId(id);
        setConversations((list) => [started, ...list]);
      }
      const { answer } = await askAssistant(id, message);
      setMessages([...before, { role: 'user', text: message }, { role: 'assistant', text: answer }]);
    } catch (problem) {
      // the question goes back into the box, so it can be sent again
      setMessages(before);
      setQuestion(message);
      setError((problem as Error).message);

      // deleted in another tab, or not used for 7 days
      if (problem instanceof ApiError && problem.code === 'CONVERSATION_NOT_FOUND') {
        setConversations((list) => list.filter((item) => item.conversationId !== openId));
        setOpenId('');
        setMessages([]);
        setError('This chat no longer exists. Send your question again to start a new one.');
      }
    }
    setWaiting(false);
    input.current?.focus();
  }

  async function remove() {
    await deleteConversation(openId);
    setConversations((list) => list.filter((item) => item.conversationId !== openId));
    newChat();
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    ask(question);
  }

  const busy = loading || waiting;

  return (
    <>
      <PageHeader title="Assistant" text="Ask about your balance, spending and transactions.">
        <button className="button secondary" onClick={newChat} disabled={busy || (!openId && !loadError)}>
          <Plus size={18} />
          New chat
        </button>
        <button className="button secondary" onClick={() => setConfirmDelete(true)} disabled={busy || !openId}>
          <Trash2 size={18} />
          Delete chat
        </button>
      </PageHeader>

      <section className="card chat">
        {conversations.length > 0 && (
          <div className="field chat-choice">
            <label htmlFor="conversation">Chat</label>
            <select id="conversation" value={openId} disabled={busy}
              onChange={(event) => load(() => show(event.target.value))}>
              <option value="">New chat</option>
              {conversations.map((item) => (
                <option key={item.conversationId} value={item.conversationId}>
                  {formatDateTime(item.createdAt)}
                </option>
              ))}
            </select>
          </div>
        )}

        <div className="chat-messages" ref={chatBox} role="log" aria-label="Messages" tabIndex={0}>
          {loading && <Loading />}
          {!loading && loadError && (
            <ErrorMessage message={loadError} onRetry={() => (openId ? load(() => show(openId)) : openLatest())} />
          )}
          {!loading && !loadError && messages.length === 0 && (
            <div className="state">
              <p>What would you like to know?</p>
              <div className="buttons chat-examples">
                {examples.map((example) => (
                  <button key={example} className="button secondary small" onClick={() => ask(example)}>
                    {example}
                  </button>
                ))}
              </div>
            </div>
          )}
          {/* always plain text, because an answer can contain words written by other people */}
          {!loading && !loadError && messages.map((message, index) => (
            <p key={index} className={`chat-message ${message.role}`}>
              <span className="sr-only">{message.role === 'user' ? 'You: ' : 'Assistant: '}</span>
              {message.text}
            </p>
          ))}
          {waiting && <p className="chat-message assistant muted">Looking that up…</p>}
        </div>

        <FormError message={error} />
        <form className="chat-form" onSubmit={submit}>
          <div className="field">
            <input ref={input} value={question} maxLength={1000} autoComplete="off" aria-label="Your question"
              placeholder="Ask a question" onChange={(event) => setQuestion(event.target.value)} />
          </div>
          <button className="button" disabled={busy || !!loadError || !question.trim()}>
            <SendHorizontal size={18} />
            Send
          </button>
        </form>
        <p className="field-hint">
          Answers are made by AI and can be wrong. Your question and the account details needed to answer it are
          sent to an outside AI provider. Never type a password or OTP here.
        </p>
      </section>

      {confirmDelete && (
        <ConfirmDialog
          title="Delete chat"
          text="All messages in this chat will be deleted. Your transactions stay as they are."
          confirmLabel="Delete chat"
          danger
          onConfirm={remove}
          onClose={() => setConfirmDelete(false)}
        />
      )}
    </>
  );
}
