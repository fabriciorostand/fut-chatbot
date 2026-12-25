import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type ChangeEvent,
  type DragEvent,
  type FormEvent,
  type KeyboardEvent,
} from 'react'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import {
  ApiError,
  CHAT_ID_STORAGE_KEY,
  FAILED_MESSAGE_STORAGE_KEY,
  INVALID_MESSAGE_STATUS,
  MAX_MESSAGE_CHARACTERS,
  TITLE_GENERATION_FAILED_STATUS,
  getChatHistory,
  listChats,
  sendFirstMessageStream,
  sendMessageStream,
  uploadFile,
  type ChatResponse,
  type FailedMessageDraft,
  type MessageFileResponse,
  type MessageStreamChunk,
  type UploadedFileType,
} from './lib/api'
import './App.css'

interface ChatMessage {
  id: string
  role: 'user' | 'assistant'
  content: string
  sources?: string[]
  files?: MessageFileResponse[]
  pending?: boolean
  error?: boolean
}

/** Arquivo escolhido (ou arrastado) que ainda não foi enviado na mensagem. */
interface StagedFile {
  localId: string
  file: File
  name: string
  status: 'uploading' | 'ready' | 'error'
  uploadedId?: string
  pageCount?: number
  emptyPages?: number[]
  type?: UploadedFileType | null
  errorMessage?: string
}

/** Mesmo limite do multipart no backend (`spring.servlet.multipart.max-file-size`). */
const MAX_FILE_SIZE_BYTES = 20 * 1024 * 1024

function chatTitle(chat: ChatResponse): string {
  return chat.title?.trim() ?? ''
}

function readFailedMessageDraft(): FailedMessageDraft | null {
  try {
    const raw = localStorage.getItem(FAILED_MESSAGE_STORAGE_KEY)
    if (!raw) return null

    const parsed = JSON.parse(raw) as Partial<FailedMessageDraft>
    if (
      (typeof parsed.chatId !== 'string' && parsed.chatId !== null) ||
      typeof parsed.text !== 'string' ||
      typeof parsed.failedAt !== 'number'
    ) {
      return null
    }
    return { chatId: parsed.chatId, text: parsed.text, failedAt: parsed.failedAt }
  } catch {
    return null
  }
}

function saveFailedMessageDraft(draft: FailedMessageDraft): void {
  try {
    localStorage.setItem(FAILED_MESSAGE_STORAGE_KEY, JSON.stringify(draft))
  } catch {
    // Sem armazenamento disponível, a mensagem continua só na tela atual.
  }
}

function clearFailedMessageDraft(): void {
  try {
    localStorage.removeItem(FAILED_MESSAGE_STORAGE_KEY)
  } catch {
    // Sem armazenamento disponível, nada a limpar.
  }
}

function createLocalId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2)}`
}

/** MIME do `.xlsx` (planilha de custos) aceito junto do PDF pelo `/api/files`. */
const XLSX_MIME_TYPE =
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'

function isPdfFile(file: File): boolean {
  return (
    file.type === 'application/pdf' ||
    file.name.toLowerCase().endsWith('.pdf')
  )
}

function isXlsxFile(file: File): boolean {
  return (
    file.type === XLSX_MIME_TYPE ||
    file.name.toLowerCase().endsWith('.xlsx')
  )
}

function isSupportedFile(file: File): boolean {
  return isPdfFile(file) || isXlsxFile(file)
}

function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1).replace('.', ',')} KB`
  }
  return `${(bytes / (1024 * 1024)).toFixed(1).replace('.', ',')} MB`
}

function SendIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="24"
      height="24"
      fill="currentColor"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M3.4 20.4 21.85 12 3.4 3.6l-.01 6.53L14 12 3.39 13.87l.01 6.53Z" />
    </svg>
  )
}

function PlusIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="20"
      height="20"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M12 5v14" />
      <path d="M5 12h14" />
    </svg>
  )
}

function PaperclipIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="18"
      height="18"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="m21.44 11.05-9.19 9.19a6 6 0 0 1-8.49-8.49l8.57-8.57A4 4 0 1 1 18 8.84l-8.59 8.57a2 2 0 0 1-2.83-2.83l8.49-8.48" />
    </svg>
  )
}

function FileIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="16"
      height="16"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z" />
      <path d="M14 2v4a2 2 0 0 0 2 2h4" />
    </svg>
  )
}

function UploadIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="36"
      height="36"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.6"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
      <path d="m17 8-5-5-5 5" />
      <path d="M12 3v12" />
    </svg>
  )
}

function CloseIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="14"
      height="14"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M18 6 6 18" />
      <path d="m6 6 12 12" />
    </svg>
  )
}

function RetryIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="14"
      height="14"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8" />
      <path d="M3 3v5h5" />
    </svg>
  )
}

function NewChatIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="20"
      height="20"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  )
}

function MenuIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="22"
      height="22"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      aria-hidden="true"
      focusable="false"
    >
      <path d="M4 6h16" />
      <path d="M4 12h16" />
      <path d="M4 18h16" />
    </svg>
  )
}

function PanelIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      width="20"
      height="20"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      aria-hidden="true"
      focusable="false"
    >
      <rect x="3" y="4" width="18" height="16" rx="2" />
      <path d="M9.5 4v16" />
    </svg>
  )
}

function TypingIndicator() {
  return (
    <span className="typing-indicator" aria-label="Digitando">
      <span />
      <span />
      <span />
    </span>
  )
}

function AssistantMessage({ message }: { message: ChatMessage }) {
  const isTyping = message.pending && message.content.length === 0

  return (
    <div className="assistant-content">
      {isTyping ? (
        <TypingIndicator />
      ) : (
        <div className={`markdown${message.error ? ' markdown--error' : ''}`}>
          <ReactMarkdown remarkPlugins={[remarkGfm]}>
            {message.content}
          </ReactMarkdown>
        </div>
      )}

      {message.sources && message.sources.length > 0 && (
        <div className="message-sources">
          <span>Fontes:</span>
          <ul>
            {message.sources.map((source, index) => (
              <li key={`${source}-${index}`}>{source}</li>
            ))}
          </ul>
        </div>
      )}
    </div>
  )
}

function App() {
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [input, setInput] = useState('')
  const [isLoadingHistory, setIsLoadingHistory] = useState(true)
  const [isStreaming, setIsStreaming] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const [chats, setChats] = useState<ChatResponse[]>([])
  const [activeChatId, setActiveChatId] = useState<string | null>(null)
  const [isLoadingChats, setIsLoadingChats] = useState(true)
  const [chatsError, setChatsError] = useState<string | null>(null)
  const [isSidebarOpen, setIsSidebarOpen] = useState(
    () => typeof window === 'undefined' || window.innerWidth > 860,
  )
  const [stagedFiles, setStagedFiles] = useState<StagedFile[]>([])
  const [isAttachMenuOpen, setIsAttachMenuOpen] = useState(false)
  const [isDraggingOver, setIsDraggingOver] = useState(false)
  const [attachNotice, setAttachNotice] = useState<string | null>(null)

  const chatIdRef = useRef<string | null>(null)
  const loadSeqRef = useRef(0)
  const messagesEndRef = useRef<HTMLDivElement>(null)
  const textareaRef = useRef<HTMLTextAreaElement>(null)
  const abortControllerRef = useRef<AbortController | null>(null)
  const fileInputRef = useRef<HTMLInputElement>(null)
  const attachMenuRef = useRef<HTMLDivElement>(null)
  const uploadControllersRef = useRef(new Map<string, AbortController>())
  const dragCounterRef = useRef(0)

  const isComposerBlocked = isLoadingHistory || isStreaming

  const scrollToBottom = useCallback(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'auto', block: 'end' })
  }, [])

  useEffect(() => {
    scrollToBottom()
  }, [messages, isLoadingHistory, scrollToBottom])

  useEffect(() => {
    textareaRef.current?.focus()
  }, [])

  // Cancela uploads em andamento ao sair da tela.
  useEffect(
    () => () => {
      uploadControllersRef.current.forEach((controller) =>
        controller.abort(),
      )
      uploadControllersRef.current.clear()
    },
    [],
  )

  // Fecha o menu do botão + ao clicar fora ou apertar Escape. (Ele também
  // se fecha ao enviar a mensagem e ao trocar de conversa, que é quando o
  // compositor fica bloqueado.)
  useEffect(() => {
    if (!isAttachMenuOpen) return

    const handlePointerDown = (event: PointerEvent) => {
      if (
        attachMenuRef.current &&
        !attachMenuRef.current.contains(event.target as Node)
      ) {
        setIsAttachMenuOpen(false)
      }
    }
    const handleKeyDown = (event: { key: string }) => {
      if (event.key === 'Escape') setIsAttachMenuOpen(false)
    }

    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [isAttachMenuOpen])

  const clearStagedFiles = useCallback(() => {
    uploadControllersRef.current.forEach((controller) => controller.abort())
    uploadControllersRef.current.clear()
    setStagedFiles([])
    setAttachNotice(null)
    setIsAttachMenuOpen(false)
  }, [])

  const rememberCreatedChat = useCallback((created: ChatResponse) => {
    chatIdRef.current = created.chatId
    setActiveChatId(created.chatId)
    localStorage.setItem(CHAT_ID_STORAGE_KEY, created.chatId)
    setChats((current) =>
      current.some((chat) => chat.chatId === created.chatId)
        ? current
        : [created, ...current],
    )
  }, [])

  const refreshChats = useCallback(async (): Promise<ChatResponse[] | null> => {
    try {
      const list = await listChats()
      setChats(list)
      setChatsError(null)
      return list
    } catch {
      setChatsError('Não foi possível carregar suas conversas anteriores.')
      return null
    }
  }, [])

  const loadChatById = useCallback(
    async (chatId: string): Promise<boolean> => {
      const seq = ++loadSeqRef.current

      chatIdRef.current = chatId
      setActiveChatId(chatId)
      localStorage.setItem(CHAT_ID_STORAGE_KEY, chatId)
      setMessages([])
      setNotice(null)
      clearStagedFiles()
      setIsLoadingHistory(true)

      try {
        const history = await getChatHistory(chatId)
        if (seq !== loadSeqRef.current) return false

        setMessages(
          history.map((item) => ({
            id: item.id,
            role: item.sender === 'USER' ? 'user' : 'assistant',
            content: item.content,
            files: item.files && item.files.length > 0 ? item.files : undefined,
          })),
        )

        const failedDraft = readFailedMessageDraft()
        if (failedDraft?.chatId === chatId) {
          setInput(failedDraft.text)
        }
        return true
      } catch (error) {
        if (seq !== loadSeqRef.current) return false

        if (error instanceof ApiError && error.status === 404) {
          setChats((current) =>
            current.filter((chat) => chat.chatId !== chatId),
          )
          chatIdRef.current = null
          setActiveChatId(null)
          localStorage.removeItem(CHAT_ID_STORAGE_KEY)
          if (readFailedMessageDraft()?.chatId === chatId) {
            clearFailedMessageDraft()
          }
          return true
        }

        throw error
      } finally {
        if (seq === loadSeqRef.current) setIsLoadingHistory(false)
      }
    },
    [clearStagedFiles],
  )

  useEffect(() => {
    let cancelled = false

    async function loadInitial() {
      try {
        await refreshChats()
        if (cancelled) return

        const storedChatId = localStorage.getItem(CHAT_ID_STORAGE_KEY)

        if (!storedChatId) {
          const failedDraft = readFailedMessageDraft()
          if (failedDraft?.chatId === null) {
            setInput(failedDraft.text)
          }
          return
        }

        await loadChatById(storedChatId)
      } catch {
        if (!cancelled) {
          setNotice(
            'Não foi possível conectar ao servidor. Verifique se a API está no ar e tente enviar uma mensagem novamente.',
          )
        }
      } finally {
        if (!cancelled) {
          setIsLoadingHistory(false)
          setIsLoadingChats(false)
        }
      }
    }

    void loadInitial()

    return () => {
      cancelled = true
      loadSeqRef.current += 1
      abortControllerRef.current?.abort()
    }
  }, [loadChatById, refreshChats])

  useEffect(() => {
    const textarea = textareaRef.current
    if (!textarea) return
    textarea.style.height = 'auto'
    const minHeight =
      Number.parseFloat(window.getComputedStyle(textarea).minHeight) || 0
    textarea.style.height = `${Math.min(
      Math.max(textarea.scrollHeight, minHeight),
      200,
    )}px`
  }, [input])

  const appendToAssistantMessage = useCallback(
    (assistantId: string, chunk: MessageStreamChunk) => {
      setMessages((current) =>
        current.map((message) => {
          if (message.id !== assistantId) return message
          return {
            ...message,
            content: message.content + chunk.content,
            sources:
              chunk.sources && chunk.sources.length > 0
                ? chunk.sources
                : message.sources,
            pending: !chunk.done,
          }
        }),
      )
    },
    [],
  )

  const markAssistantMessageAsError = useCallback(
    (assistantId: string, text: string) => {
      setMessages((current) =>
        current.map((message) =>
          message.id === assistantId
            ? { ...message, content: text, pending: false, error: true }
            : message,
        ),
      )
    },
    [],
  )

  const adoptCreatedChatId = useCallback(
    (chatId: string) => {
      rememberCreatedChat({
        chatId,
        title: null,
        createdAt: new Date().toISOString(),
      })
    },
    [rememberCreatedChat],
  )

  const streamAssistantReply = useCallback(
    async (userText: string, assistantId: string, fileIds: string[] = []) => {
      const controller = new AbortController()
      abortControllerRef.current = controller
      const appendChunk = (chunk: MessageStreamChunk) =>
        appendToAssistantMessage(assistantId, chunk)

      const currentChatId = chatIdRef.current
      if (!currentChatId) {
        await sendFirstMessageStream(
          userText,
          appendChunk,
          controller.signal,
          adoptCreatedChatId,
          fileIds,
        )
        return
      }

      try {
        await sendMessageStream(
          currentChatId,
          userText,
          appendChunk,
          controller.signal,
          fileIds,
        )
      } catch (error) {
        if (!(error instanceof ApiError) || error.status !== 404) {
          throw error
        }

        // O chat sumiu no servidor: a conversa volta a ser uma ainda não criada.
        chatIdRef.current = null
        setActiveChatId(null)
        localStorage.removeItem(CHAT_ID_STORAGE_KEY)
        await sendFirstMessageStream(
          userText,
          appendChunk,
          controller.signal,
          adoptCreatedChatId,
          fileIds,
        )
      }
    },
    [adoptCreatedChatId, appendToAssistantMessage],
  )

  const startFileUpload = useCallback((localId: string, file: File) => {
    uploadControllersRef.current.get(localId)?.abort()
    const controller = new AbortController()
    uploadControllersRef.current.set(localId, controller)

    uploadFile(file, controller.signal)
      .then((uploaded) => {
        setStagedFiles((current) => {
          // O backend deduplica pelo conteúdo: se outro anexo já é esse
          // mesmo arquivo, este sai da lista em vez de duplicar.
          if (
            current.some(
              (staged) =>
                staged.localId !== localId && staged.uploadedId === uploaded.id,
            )
          ) {
            return current.filter((staged) => staged.localId !== localId)
          }
          return current.map((staged) =>
            staged.localId === localId
              ? {
                  ...staged,
                  name: uploaded.name,
                  status: 'ready' as const,
                  uploadedId: uploaded.id,
                  pageCount: uploaded.pageCount,
                  emptyPages: uploaded.emptyPages,
                  type: uploaded.type,
                  errorMessage: undefined,
                }
              : staged,
          )
        })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        const message =
          error instanceof ApiError
            ? error.message
            : 'Não foi possível enviar o arquivo. Tente de novo.'
        setStagedFiles((current) =>
          current.map((staged) =>
            staged.localId === localId
              ? { ...staged, status: 'error' as const, errorMessage: message }
              : staged,
          ),
        )
      })
      .finally(() => {
        if (uploadControllersRef.current.get(localId) === controller) {
          uploadControllersRef.current.delete(localId)
        }
      })
  }, [])

  const addFiles = (fileList: FileList | File[]) => {
    if (isComposerBlocked) return

    const selected = Array.from(fileList)
    if (selected.length === 0) return

    let invalidCount = 0
    let oversizedCount = 0
    let duplicateCount = 0
    const accepted: StagedFile[] = []

    for (const file of selected) {
      if (!isSupportedFile(file)) {
        invalidCount += 1
        continue
      }
      if (file.size > MAX_FILE_SIZE_BYTES) {
        oversizedCount += 1
        continue
      }
      const isDuplicate =
        stagedFiles.some(
          (staged) =>
            staged.file.name === file.name &&
            staged.file.size === file.size &&
            staged.file.lastModified === file.lastModified,
        ) ||
        accepted.some(
          (staged) =>
            staged.file.name === file.name &&
            staged.file.size === file.size &&
            staged.file.lastModified === file.lastModified,
        )
      if (isDuplicate) {
        duplicateCount += 1
        continue
      }
      accepted.push({
        localId: createLocalId(),
        file,
        name: file.name,
        status: 'uploading',
      })
    }

    const notices: string[] = []
    if (invalidCount > 0) {
      notices.push(
        `Não foi possível adicionar ${invalidCount} ${invalidCount > 1 ? 'arquivos' : 'arquivo'}: envie apenas PDFs ou planilhas (.xlsx).`,
      )
    }
    if (oversizedCount > 0) {
      notices.push(
        `${oversizedCount} ${oversizedCount > 1 ? 'arquivos maiores' : 'arquivo maior'} que 20 MB não foi adicionado.`,
      )
    }
    if (duplicateCount > 0) {
      notices.push(
        `${duplicateCount} ${duplicateCount > 1 ? 'arquivos já estavam' : 'arquivo já estava'} anexado${duplicateCount > 1 ? 's' : ''}.`,
      )
    }
    setAttachNotice(notices.length > 0 ? notices.join(' ') : null)

    if (accepted.length === 0) return
    setStagedFiles((current) => [...current, ...accepted])
    accepted.forEach((staged) => startFileUpload(staged.localId, staged.file))
  }

  const removeStagedFile = (localId: string) => {
    if (isComposerBlocked) return
    uploadControllersRef.current.get(localId)?.abort()
    uploadControllersRef.current.delete(localId)
    setStagedFiles((current) =>
      current.filter((staged) => staged.localId !== localId),
    )
  }

  const retryStagedFile = (localId: string) => {
    if (isComposerBlocked) return
    const staged = stagedFiles.find((item) => item.localId === localId)
    if (!staged || staged.status !== 'error') return
    setStagedFiles((current) =>
      current.map((item) =>
        item.localId === localId
          ? { ...item, status: 'uploading' as const, errorMessage: undefined }
          : item,
      ),
    )
    startFileUpload(localId, staged.file)
  }

  const handleFileInputChange = (event: ChangeEvent<HTMLInputElement>) => {
    if (event.target.files) addFiles(event.target.files)
    // Limpa o campo para permitir escolher o mesmo arquivo de novo depois
    // de removê-lo da lista de anexos.
    event.target.value = ''
  }

  const openFilePicker = () => {
    setIsAttachMenuOpen(false)
    fileInputRef.current?.click()
  }

  const handleDragEnter = (event: DragEvent<HTMLDivElement>) => {
    if (!event.dataTransfer.types.includes('Files')) return
    event.preventDefault()
    dragCounterRef.current += 1
    if (!isComposerBlocked) setIsDraggingOver(true)
  }

  const handleDragOver = (event: DragEvent<HTMLDivElement>) => {
    if (!event.dataTransfer.types.includes('Files')) return
    event.preventDefault()
    event.dataTransfer.dropEffect = 'copy'
  }

  const handleDragLeave = (event: DragEvent<HTMLDivElement>) => {
    if (!event.dataTransfer.types.includes('Files')) return
    dragCounterRef.current -= 1
    if (dragCounterRef.current <= 0) {
      dragCounterRef.current = 0
      setIsDraggingOver(false)
    }
  }

  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    if (!event.dataTransfer.types.includes('Files')) return
    event.preventDefault()
    dragCounterRef.current = 0
    setIsDraggingOver(false)
    addFiles(event.dataTransfer.files)
  }

  const handleDragEnd = () => {
    dragCounterRef.current = 0
    setIsDraggingOver(false)
  }

  const handleSend = useCallback(
    async (rawText: string) => {
      const text = rawText.trim()
      const readyFiles = stagedFiles.filter(
        (staged) => staged.status === 'ready' && staged.uploadedId,
      )
      if (
        (!text && readyFiles.length === 0) ||
        isStreaming ||
        isLoadingHistory ||
        stagedFiles.some((staged) => staged.status !== 'ready')
      ) {
        return
      }

      const filesToSend = [
        ...new Map(
          readyFiles.map((staged) => [
            staged.uploadedId as string,
            { id: staged.uploadedId as string, name: staged.name },
          ]),
        ).values(),
      ]

      const userMessage: ChatMessage = {
        id: createLocalId(),
        role: 'user',
        content: text,
        files: filesToSend.length > 0 ? filesToSend : undefined,
      }
      const assistantMessage: ChatMessage = {
        id: createLocalId(),
        role: 'assistant',
        content: '',
        pending: true,
      }

      setMessages((current) => [...current, userMessage, assistantMessage])
      setInput('')
      setAttachNotice(null)
      setIsAttachMenuOpen(false)
      setNotice(null)
      setIsStreaming(true)

      try {
        await streamAssistantReply(
          text,
          assistantMessage.id,
          filesToSend.map((file) => file.id),
        )

        clearFailedMessageDraft()
        clearStagedFiles()

        setMessages((current) =>
          current.map((message) => {
            if (message.id !== assistantMessage.id) return message
            if (!message.pending) return message
            return message.content
              ? { ...message, pending: false }
              : {
                  ...message,
                  pending: false,
                  error: true,
                  content:
                    'Não recebi uma resposta. Tente enviar a mensagem novamente.',
                }
          }),
        )
      } catch (error) {
        if (
          error instanceof ApiError &&
          error.status === TITLE_GENERATION_FAILED_STATUS
        ) {
          saveFailedMessageDraft({
            chatId: chatIdRef.current,
            text,
            failedAt: Date.now(),
          })
        }

        const isInvalidMessage =
          error instanceof ApiError && error.status === INVALID_MESSAGE_STATUS

        markAssistantMessageAsError(
          assistantMessage.id,
          isInvalidMessage
            ? 'Sua mensagem não foi aceita. Confira se ela tem no máximo 8.000 caracteres e envie de novo.'
            : 'Não foi possível enviar sua mensagem. Verifique se a API está no ar e tente novamente.',
        )
      } finally {
        setIsStreaming(false)
        abortControllerRef.current = null
        void refreshChats()
        textareaRef.current?.focus()
      }
    },
    [
      clearStagedFiles,
      isLoadingHistory,
      isStreaming,
      markAssistantMessageAsError,
      refreshChats,
      stagedFiles,
      streamAssistantReply,
    ],
  )

  const closeSidebarOnMobile = useCallback(() => {
    if (window.innerWidth <= 860) setIsSidebarOpen(false)
  }, [])

  const handleNewChat = useCallback(() => {
    if (isStreaming || isLoadingHistory) return

    closeSidebarOnMobile()

    // Já está numa conversa vazia (criada ou ainda não criada): reaproveita.
    if (messages.length === 0) {
      textareaRef.current?.focus()
      return
    }

    // Nada é persistido ainda: o chat só nasce no backend quando a primeira
    // mensagem for enviada e o título for gerado.
    loadSeqRef.current += 1
    chatIdRef.current = null
    setActiveChatId(null)
    localStorage.removeItem(CHAT_ID_STORAGE_KEY)
    setMessages([])
    setInput('')
    setNotice(null)
    clearStagedFiles()
    setIsLoadingHistory(false)

    const failedDraft = readFailedMessageDraft()
    if (failedDraft?.chatId === null) {
      setInput(failedDraft.text)
    }

    textareaRef.current?.focus()
  }, [
    clearStagedFiles,
    closeSidebarOnMobile,
    isLoadingHistory,
    isStreaming,
    messages.length,
  ])

  const handleOpenChat = useCallback(
    async (chatId: string) => {
      closeSidebarOnMobile()

      if (isStreaming || isLoadingHistory) return
      if (chatId === activeChatId && messages.length > 0) {
        textareaRef.current?.focus()
        return
      }

      try {
        await loadChatById(chatId)
      } catch {
        setNotice(
          'Não foi possível carregar essa conversa. Verifique se a API está no ar e tente novamente.',
        )
      }
      textareaRef.current?.focus()
    },
    [
      activeChatId,
      closeSidebarOnMobile,
      isLoadingHistory,
      isStreaming,
      loadChatById,
      messages.length,
    ],
  )

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    void handleSend(input)
  }

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      void handleSend(input)
    }
  }

  const activeChat = chats.find((chat) => chat.chatId === activeChatId)

  const readyStagedFiles = stagedFiles.filter(
    (staged) => staged.status === 'ready',
  )
  const canSend =
    Boolean(input.trim() || readyStagedFiles.length > 0) &&
    stagedFiles.every((staged) => staged.status === 'ready') &&
    !isStreaming &&
    !isLoadingHistory

  return (
    <div
      className={`chat-shell${isSidebarOpen ? ' chat-shell--sidebar-open' : ' chat-shell--sidebar-closed'}`}
      onDragEnter={handleDragEnter}
      onDragOver={handleDragOver}
      onDragLeave={handleDragLeave}
      onDrop={handleDrop}
      onDragEnd={handleDragEnd}
    >
      <aside className="sidebar" aria-label="Conversas">
        <div className="sidebar-top">
          <span className="sidebar-brand">Licita Chatbot</span>
          <button
            type="button"
            className="icon-button"
            onClick={() => setIsSidebarOpen(false)}
            aria-label="Fechar barra lateral"
          >
            <PanelIcon />
          </button>
        </div>

        <button
          type="button"
          className="new-chat-button"
          onClick={handleNewChat}
          disabled={isStreaming || isLoadingHistory}
        >
          <NewChatIcon />
          <span>Novo chat</span>
        </button>

        <div className="chat-list-section">
          <h2 className="chat-list-heading">Recentes</h2>
          <nav className="chat-list" aria-label="Conversas anteriores">
            {isLoadingChats && chats.length === 0 ? (
              <p className="chat-list-status">Carregando conversas…</p>
            ) : chats.length === 0 ? (
              <>
                <p className="chat-list-status">
                  {chatsError ??
                    'Nenhuma conversa ainda. Envie uma mensagem para começar.'}
                </p>
                {chatsError && (
                  <button
                    type="button"
                    className="chat-list-retry"
                    onClick={() => {
                      setIsLoadingChats(true)
                      void refreshChats().finally(() =>
                        setIsLoadingChats(false),
                      )
                    }}
                  >
                    Tentar de novo
                  </button>
                )}
              </>
            ) : (
              <>
                <ul className="chat-list-items">
                  {chats.map((chat) => (
                    <li key={chat.chatId}>
                      <button
                        type="button"
                        className={`chat-list-item${
                          chat.chatId === activeChatId
                            ? ' chat-list-item--active'
                            : ''
                        }`}
                        onClick={() => void handleOpenChat(chat.chatId)}
                        disabled={isStreaming || isLoadingHistory}
                        aria-current={
                          chat.chatId === activeChatId ? 'true' : undefined
                        }
                        aria-label={
                          chatTitle(chat) ? undefined : 'Conversa sem título'
                        }
                        title={chatTitle(chat) || undefined}
                      >
                        <span className="chat-list-item-title">
                          {chatTitle(chat)}
                        </span>
                      </button>
                    </li>
                  ))}
                </ul>
                {chatsError && (
                  <p className="chat-list-status chat-list-status--error">
                    {chatsError}
                  </p>
                )}
              </>
            )}
          </nav>
        </div>
      </aside>

      {isSidebarOpen && (
        <button
          type="button"
          className="sidebar-backdrop"
          aria-label="Fechar barra lateral"
          onClick={() => setIsSidebarOpen(false)}
        />
      )}

      <div className="chat-area">
        <header className="chat-header">
          <button
            type="button"
            className="icon-button"
            onClick={() => setIsSidebarOpen((open) => !open)}
            aria-expanded={isSidebarOpen}
            aria-label={
              isSidebarOpen ? 'Fechar barra lateral' : 'Abrir barra lateral'
            }
          >
            <MenuIcon />
          </button>
          <span className="chat-header-title">
            {activeChat && chatTitle(activeChat)
              ? chatTitle(activeChat)
              : 'Licita Chatbot'}
          </span>
        </header>

        <main className="chat-main">
        <div className="messages-scroll">
          <div className="messages-column">
            {messages.length === 0 ? (
              <div className="welcome">
                <h1>Como posso ajudar?</h1>
                {isLoadingHistory && (
                  <p className="welcome-loading">Carregando conversa…</p>
                )}
              </div>
            ) : (
              messages.map((message) =>
                message.role === 'user' ? (
                  <div key={message.id} className="message message--user">
                    <div className="user-bubble">
                      {message.files && message.files.length > 0 && (
                        <ul
                          className={`message-files${message.content ? '' : ' message-files--only'}`}
                        >
                          {message.files.map((file) => (
                            <li key={file.id} className="message-file">
                              <FileIcon />
                              <span>{file.name}</span>
                            </li>
                          ))}
                        </ul>
                      )}
                      {message.content}
                    </div>
                  </div>
                ) : (
                  <div key={message.id} className="message message--assistant">
                    <AssistantMessage message={message} />
                  </div>
                ),
              )
            )}
            <div ref={messagesEndRef} />
          </div>
        </div>
      </main>

      <footer className="composer-area">
        <div className="composer-column">
          {notice && messages.length > 0 && (
            <p className="composer-notice" role="status">
              {notice}
            </p>
          )}

          <form className="composer-form" onSubmit={handleSubmit}>
            <input
              ref={fileInputRef}
              type="file"
              accept="application/pdf,.pdf,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,.xlsx"
              multiple
              hidden
              onChange={handleFileInputChange}
            />
            <div className="composer-field">
              {attachNotice && (
                <p className="attach-notice" role="status">
                  {attachNotice}
                </p>
              )}

              {input.length >= MAX_MESSAGE_CHARACTERS && (
                <p className="attach-notice" role="status">
                  A mensagem chegou ao limite de 8.000 caracteres. Se você colou
                  um texto maior, o final foi cortado.
                </p>
              )}

              {stagedFiles.length > 0 && (
                <ul className="staged-files" aria-label="Arquivos anexados">
                  {stagedFiles.map((staged) => (
                    <li
                      key={staged.localId}
                      className={`staged-file${staged.status === 'error' ? ' staged-file--error' : ''}`}
                      title={
                        staged.status === 'error'
                          ? staged.errorMessage
                          : undefined
                      }
                    >
                      {staged.status === 'uploading' ? (
                        <span
                          className="staged-file-spinner"
                          aria-hidden="true"
                        />
                      ) : (
                        <FileIcon />
                      )}
                      <span className="staged-file-name">{staged.name}</span>
                      <span className="staged-file-detail">
                        {staged.status === 'uploading'
                          ? 'Enviando…'
                          : staged.status === 'error'
                            ? (staged.errorMessage ?? 'Erro ao enviar')
                            : staged.type === 'COST_SHEET'
                              ? `${formatFileSize(staged.file.size)} • Planilha de custos`
                              : `${formatFileSize(staged.file.size)}${staged.pageCount ? ` • ${staged.pageCount} ${staged.pageCount === 1 ? 'pág.' : 'págs.'}` : ''}`}
                      </span>
                      {staged.status === 'error' && (
                        <button
                          type="button"
                          className="staged-file-action"
                          onClick={() => retryStagedFile(staged.localId)}
                          disabled={isComposerBlocked}
                          aria-label={`Tentar enviar ${staged.name} de novo`}
                        >
                          <RetryIcon />
                        </button>
                      )}
                      <button
                        type="button"
                        className="staged-file-action"
                        onClick={() => removeStagedFile(staged.localId)}
                        disabled={isComposerBlocked}
                        aria-label={`Remover ${staged.name}`}
                      >
                        <CloseIcon />
                      </button>
                    </li>
                  ))}
                </ul>
              )}

              <div className="composer-input-row">
                <div className="attach-wrap" ref={attachMenuRef}>
                  <button
                    type="button"
                    className={`attach-button${isAttachMenuOpen ? ' attach-button--open' : ''}`}
                    onClick={() => setIsAttachMenuOpen((open) => !open)}
                    disabled={isComposerBlocked}
                    aria-haspopup="menu"
                    aria-expanded={isAttachMenuOpen}
                    aria-label="Adicionar arquivos"
                  >
                    <PlusIcon />
                  </button>
                  {isAttachMenuOpen && (
                    <div
                      className="attach-menu"
                      role="menu"
                      aria-label="Ações de anexo"
                    >
                      <button
                        type="button"
                        className="attach-menu-item"
                        role="menuitem"
                        onClick={openFilePicker}
                      >
                        <PaperclipIcon />
                        <span className="attach-menu-item-text">
                          <span>Adicionar arquivos</span>
                          <span className="attach-menu-item-subtitle">
                            PDF ou planilha (.xlsx) de até 20 MB
                          </span>
                        </span>
                      </button>
                    </div>
                  )}
                </div>

                <label htmlFor="chat-input" className="sr-only">
                  Escreva sua mensagem
                </label>
                <textarea
                  ref={textareaRef}
                  id="chat-input"
                  value={input}
                  onChange={(event) => setInput(event.target.value)}
                  onKeyDown={handleKeyDown}
                  placeholder="Escreva sua mensagem..."
                  maxLength={MAX_MESSAGE_CHARACTERS}
                  rows={1}
                  disabled={isLoadingHistory}
                  autoComplete="off"
                />
              </div>
            </div>

            <button
              type="submit"
              className="send-button"
              aria-label="Enviar mensagem"
              disabled={!canSend}
            >
              <SendIcon />
            </button>
          </form>

          <p className="disclaimer">
            <span aria-hidden="true">•</span> O chatbot pode cometer erros.
            Verifique informações importantes.
          </p>

          {notice && messages.length === 0 && (
            <p className="composer-notice" role="status">
              {notice}
            </p>
          )}
        </div>
        </footer>
      </div>

      {isDraggingOver && (
        <div className="drop-overlay" aria-hidden="true">
          <UploadIcon />
          <p className="drop-overlay-title">Solte os arquivos para adicionar</p>
          <p className="drop-overlay-subtitle">Apenas PDFs ou planilhas (.xlsx) de até 20 MB</p>
        </div>
      )}
    </div>
  )
}

export default App
