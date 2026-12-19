import { useContext, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Alert, Box, Button, Chip, CircularProgress, FormControl, InputLabel, Link, MenuItem, Paper, Select,
	Stack, TextField, Typography } from '@mui/material';
import CheckIcon from '@mui/icons-material/Check';
import { ChatBox } from '@mui/x-chat';
import { useChat, type ChatToolInvocationState } from '@mui/x-chat/headless';
import './Chatbot.css';
import { AuthContext } from '../App';
import i18n from '../i18n';
import { UserContext } from '../rest/models/UserContext';
import { loginWithHattrick } from '../rest/clients/AuthClient';
import { ChatbotHttpError, ChatModel, getChatModels } from '../rest/clients/ChatbotClient';
import { chatbotErrorMessage, ChatbotSettings, createChatbotAdapter } from './chatbotAdapter';

// The key lives only in this tab's session storage: it's gone when the tab is closed, and "Forget key" removes it
const keyStorageItem = 'openai_key'
const modelStorageItem = 'chatbot_model'

const Chatbot = () => {
	const t = useTranslation().t
	const userContext = useContext(AuthContext)

	let content
	if (userContext === undefined) {
		content = <Box sx={{ display: 'flex', justifyContent: 'center', p: 4 }}><CircularProgress /></Box>
	} else if (userContext === null || userContext.teams.length === 0) {
		content = <LoginRequired />
	} else {
		content = <ChatbotForUser userContext={userContext} />
	}

	// The fixed "Buy me a coffee" button (index.html) covers the chat's send button, so it's hidden on this page
	useEffect(() => {
		document.body.classList.add('chatbot-page')
		return () => document.body.classList.remove('chatbot-page')
	}, [])

	return <Box sx={{ mt: 3, mb: 3 }}>
		<Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 1 }}>
			<Typography variant="h5" component="h1">{t('chatbot.title')}</Typography>
			<Chip label={t('chatbot.beta')} size="small" color="warning" />
		</Stack>
		<Typography variant="body2" sx={{ mb: 2 }}>{t('chatbot.intro')}</Typography>
		{content}
	</Box>
}

const LoginRequired = () => {
	const t = useTranslation().t
	return <Alert severity="info"
		action={<Button color="inherit" size="small" onClick={loginWithHattrick}>{t('chatbot.login_button')}</Button>}>
		{t('chatbot.login_required')}
	</Alert>
}

function preferredModel(models: ChatModel[]): string {
	const saved = localStorage.getItem(modelStorageItem)
	if (saved && models.some(m => m.id === saved)) return saved
	// A small, cheap model without a date suffix (gpt-5-mini rather than gpt-5-mini-2025-08-07)
	const mini = models.find(m => m.id.includes('mini') && !/\d{4}-\d{2}-\d{2}/.test(m.id))
	return (mini ?? models[0]).id
}

function errorText(e: unknown): string {
	if (e instanceof ChatbotHttpError) return chatbotErrorMessage(e.status, e.message)
	return i18n.t('chatbot.error.network')
}

const ChatbotForUser = ({ userContext }: { userContext: UserContext }) => {
	const t = useTranslation().t
	const requestToken = localStorage.getItem('request_token') ?? ''

	const [openAIKey, setOpenAIKey] = useState<string | null>(() => sessionStorage.getItem(keyStorageItem))
	const [models, setModels] = useState<ChatModel[] | null>(null)
	const [model, setModel] = useState('')
	const [error, setError] = useState<string | null>(null)
	const [teamId, setTeamId] = useState(userContext.teams[0].teamId)
	// Changing it remounts ChatBox, which starts a new, empty chat
	const [chatNumber, setChatNumber] = useState(0)

	// Validates the key by loading the models it can use
	useEffect(() => {
		if (!openAIKey) return
		const controller = new AbortController()
		setError(null)
		getChatModels(requestToken, openAIKey, controller.signal).then(list => {
			if (list.length === 0) {
				sessionStorage.removeItem(keyStorageItem)
				setOpenAIKey(null)
				setError(t('chatbot.no_models'))
				return
			}
			sessionStorage.setItem(keyStorageItem, openAIKey)
			setModels(list)
			setModel(preferredModel(list))
		}).catch(e => {
			if (controller.signal.aborted) return
			sessionStorage.removeItem(keyStorageItem)
			setOpenAIKey(null)
			setError(errorText(e))
		})
		return () => controller.abort()
	// Runs only when the key changes, a language switch must not validate the key again
	// eslint-disable-next-line react-hooks/exhaustive-deps
	}, [openAIKey])

	const settings = useRef<ChatbotSettings>({ requestToken, openAIKey: '', model: '', teamId })
	useEffect(() => {
		settings.current = { requestToken, openAIKey: openAIKey ?? '', model, teamId }
	})
	const adapter = useMemo(() => createChatbotAdapter(() => settings.current), [])

	const forgetKey = () => {
		sessionStorage.removeItem(keyStorageItem)
		setOpenAIKey(null)
		setModels(null)
		setChatNumber(n => n + 1)
	}

	if (!openAIKey || !models) {
		return <KeyForm loading={!!openAIKey} error={error} onSubmit={key => setOpenAIKey(key)} />
	}

	const teamName = userContext.teams.find(team => team.teamId === teamId)?.teamName ?? ''

	return <Stack spacing={2}>
		<Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { sm: 'center' } }}>
			<FormControl size="small" sx={{ minWidth: 200 }}>
				<InputLabel id="chatbot-team-label">{t('chatbot.team')}</InputLabel>
				<Select labelId="chatbot-team-label" label={t('chatbot.team')} value={teamId}
					onChange={e => {
						// One chat covers one team: the model's instructions and tools use the selected team
						setTeamId(Number(e.target.value))
						setChatNumber(n => n + 1)
					}}>
					{userContext.teams.map(team =>
						<MenuItem key={team.teamId} value={team.teamId}>{team.teamName}</MenuItem>)}
				</Select>
			</FormControl>
			<FormControl size="small" sx={{ minWidth: 220 }}>
				<InputLabel id="chatbot-model-label">{t('chatbot.model')}</InputLabel>
				<Select labelId="chatbot-model-label" label={t('chatbot.model')} value={model}
					MenuProps={{ slotProps: { paper: { sx: { maxHeight: 400 } } } }}
					onChange={e => {
						setModel(e.target.value)
						localStorage.setItem(modelStorageItem, e.target.value)
					}}>
					{models.map(m => <MenuItem key={m.id} value={m.id}>{m.id}</MenuItem>)}
				</Select>
			</FormControl>
			<Box sx={{ flexGrow: 1 }} />
			<Button variant="outlined" size="small" onClick={() => setChatNumber(n => n + 1)}>{t('chatbot.new_chat')}</Button>
			<Button variant="outlined" size="small" color="error" onClick={forgetKey}>{t('chatbot.key.forget')}</Button>
		</Stack>
		<Alert severity="info" sx={{ py: 0 }}>
			{t('chatbot.team_notice')} {t('chatbot.storage_notice')}
		</Alert>
		<ChatBox
			key={`${teamId}-${chatNumber}`}
			adapter={adapter}
			features={{ attachments: false, conversationList: false, conversationHeader: false, suggestions: true }}
			suggestions={[t('chatbot.suggestion.next_opponent'), t('chatbot.suggestion.last_match'), t('chatbot.suggestion.weather')]}
			localeText={{
				composerInputPlaceholder: t('chatbot.placeholder'),
				threadNoMessagesLabel: t('chatbot.empty', { team: teamName }),
				threadNoMessagesHelperText: '',
				retryButtonLabel: t('chatbot.retry'),
				messageAuthorUserLabel: t('chatbot.author_user'),
				messageAuthorAssistantLabel: t('chatbot.author_assistant'),
			}}
			partRenderers={{
				'dynamic-tool': ({ part, message }) => <ToolStatus toolName={part.toolInvocation.toolName}
					state={part.toolInvocation.state} input={part.toolInvocation.input} streaming={message.status === 'streaming'} />,
				'tool': ({ part, message }) => <ToolStatus toolName={part.toolInvocation.toolName}
					state={part.toolInvocation.state} input={part.toolInvocation.input} streaming={message.status === 'streaming'} />,
			}}
			sx={{ position: 'relative', height: '65vh', minHeight: 420, border: '1px solid', borderColor: 'divider', borderRadius: 1 }}
		>
			<StopButton />
		</ChatBox>
	</Stack>
}

const KeyForm = (props: { loading: boolean, error: string | null, onSubmit: (key: string) => void }) => {
	const t = useTranslation().t
	const [key, setKey] = useState('')

	const submit = (e: FormEvent) => {
		e.preventDefault()
		if (key.trim()) props.onSubmit(key.trim())
	}

	return <Paper variant="outlined" sx={{ p: 2 }}>
		<Stack spacing={1.5}>
			<Typography variant="subtitle1"><strong>{t('chatbot.key.title')}</strong></Typography>
			<Typography variant="body2">{t('chatbot.key.why')}</Typography>
			<Typography variant="body2">{t('chatbot.key.not_saved')}</Typography>
			<Typography variant="body2">{t('chatbot.key.tip')}</Typography>
			<Typography variant="body2">{t('chatbot.storage_notice')}</Typography>
			<Link href="https://platform.openai.com/api-keys" target="_blank" rel="noopener noreferrer" variant="body2">
				{t('chatbot.key.get_key')}
			</Link>
			{props.error && <Alert severity="error">{props.error}</Alert>}
			<Stack component="form" direction={{ xs: 'column', sm: 'row' }} spacing={1} onSubmit={submit} autoComplete="off">
				<TextField size="small" type="password" label={t('chatbot.key.label')} value={key}
					onChange={e => setKey(e.target.value)} sx={{ flexGrow: 1 }} disabled={props.loading}
					slotProps={{ htmlInput: { autoComplete: 'off', spellCheck: false } }} />
				<Button type="submit" variant="contained" disabled={props.loading || !key.trim()}
					sx={{ backgroundColor: '#0a720a' }}>
					{props.loading ? <CircularProgress size={20} color="inherit" /> : t('chatbot.key.connect')}
				</Button>
			</Stack>
		</Stack>
	</Paper>
}

// ChatBox has no stop button of its own
const StopButton = () => {
	const t = useTranslation().t
	const { isStreaming, stopStreaming } = useChat()
	if (!isStreaming) return null
	return <Button size="small" variant="outlined" onClick={() => stopStreaming()}
		sx={{ position: 'absolute', top: 8, right: 8, zIndex: 1, backgroundColor: 'background.paper' }}>
		{t('chatbot.stop')}
	</Button>
}

// A tool run of the backend ("status" event), shown as a progress line inside the answer
const ToolStatus = (props: { toolName: string, state: ChatToolInvocationState, input: unknown, streaming: boolean }) => {
	const t = useTranslation().t
	const fallback = (props.input as { message?: string } | undefined)?.message ?? props.toolName
	const running = props.streaming && (props.state === 'input-streaming' || props.state === 'input-available')
	return <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, color: 'text.secondary', fontSize: '0.85rem', my: 0.5 }}>
		{running ? <CircularProgress size={12} /> : <CheckIcon sx={{ fontSize: '1rem' }} />}
		<span>{t(`chatbot.tool.${props.toolName}`, { defaultValue: fallback })}</span>
	</Box>
}

export default Chatbot
