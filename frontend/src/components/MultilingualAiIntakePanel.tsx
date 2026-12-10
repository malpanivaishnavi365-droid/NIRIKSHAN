import React, { useState } from 'react';
import { Mic, MicOff, Sparkles, CheckCircle2, AlertTriangle, X } from 'lucide-react';
import { runCitizenAiIntake, CitizenIntakeResult, CitizenIntakeDraft } from '../api/agentic';

interface MultilingualAiIntakePanelProps {
  district?: string;
  onConfirmDraft: (draft: CitizenIntakeDraft) => void;
}

export const MultilingualAiIntakePanel: React.FC<MultilingualAiIntakePanelProps> = ({
  district,
  onConfirmDraft,
}) => {
  const [language, setLanguage] = useState<'mr' | 'hi' | 'en'>('en');
  const [inputText, setInputText] = useState('');
  const [listening, setListening] = useState(false);
  const [recordingAudio, setRecordingAudio] = useState(false);
  const [recordedAudioUrl, setRecordedAudioUrl] = useState<string | null>(null);
  const mediaRecorderRef = React.useRef<MediaRecorder | null>(null);
  const recognitionRef = React.useRef<any>(null);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<CitizenIntakeResult | null>(null);
  const [editableTitle, setEditableTitle] = useState('');
  const [editableDesc, setEditableDesc] = useState('');
  const [voiceError, setVoiceError] = useState<string | null>(null);

  const startMediaRecorderFallback = async () => {
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const recorder = new MediaRecorder(stream);
      const chunks: BlobPart[] = [];
      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) chunks.push(e.data);
      };
      recorder.onstop = () => {
        stream.getTracks().forEach((t) => t.stop());
        const blob = new Blob(chunks, { type: recorder.mimeType || 'audio/webm' });
        const url = URL.createObjectURL(blob);
        setRecordedAudioUrl(url);
        setRecordingAudio(false);
        setVoiceError(
          'Audio recorded successfully. Live cloud Speech-to-Text is disabled in this embedded browser; please review/type the text below to structure your request.'
        );
      };
      mediaRecorderRef.current = recorder;
      recorder.start();
      setRecordingAudio(true);
      setVoiceError(null);
    } catch {
      setVoiceError('Microphone hardware unavailable or permission denied in browser settings.');
    }
  };

  const handleVoiceToggle = async () => {
    setVoiceError(null);

    if (recordingAudio && mediaRecorderRef.current) {
      mediaRecorderRef.current.stop();
      return;
    }

    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }

    // Request microphone permission first
    if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
      try {
        const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
        stream.getTracks().forEach((t) => t.stop());
      } catch (err: any) {
        const errName = err?.name || '';
        if (errName === 'NotAllowedError' || errName === 'PermissionDeniedError') {
          setVoiceError('Microphone permission denied. Click the lock/mic icon in the address bar to allow microphone access.');
        } else if (errName === 'NotFoundError' || errName === 'DevicesNotFoundError') {
          setVoiceError('No physical microphone device detected.');
        } else {
          setVoiceError(`Microphone access error (${errName || 'unknown'}).`);
        }
        return;
      }
    }

    const SpeechRecognition =
      (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    if (!SpeechRecognition) {
      await startMediaRecorderFallback();
      return;
    }

    const recognition = new SpeechRecognition();
    recognitionRef.current = recognition;
    recognition.lang = language === 'mr' ? 'mr-IN' : language === 'hi' ? 'hi-IN' : 'en-IN';
    recognition.interimResults = false;
    recognition.onstart = () => setListening(true);
    recognition.onend = () => setListening(false);
    recognition.onerror = async (event: any) => {
      setListening(false);
      const code = event?.error || '';
      if (code === 'not-allowed') {
        setVoiceError('Microphone permission denied by browser.');
      } else if (code === 'no-speech') {
        setVoiceError('No speech detected. Please speak clearly and retry.');
      } else {
        // Embedded WebView / Chromium without Google Speech API key -> fall back to local MediaRecorder audio capture
        await startMediaRecorderFallback();
      }
    };
    recognition.onresult = (event: any) => {
      const transcript = event.results?.[0]?.[0]?.transcript;
      if (transcript) {
        setInputText((prev) => (prev ? `${prev} ${transcript}` : transcript));
      }
    };
    recognition.start();
  };

  const handleAnalyze = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputText.trim()) return;
    setLoading(true);
    try {
      const res = await runCitizenAiIntake(inputText, language, district);
      setResult(res);
      setEditableTitle(res.draft.title);
      setEditableDesc(res.draft.description);
    } finally {
      setLoading(false);
    }
  };

  const handleConfirm = () => {
    if (!result) return;
    onConfirmDraft({
      ...result.draft,
      title: editableTitle || result.draft.title,
      description: editableDesc || result.draft.description,
    });
    setResult(null);
  };

  return (
    <div className="bg-[#FAF8F5] border border-[#E5E1D7] rounded-2xl p-5 space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-xs font-bold text-[#315B48]">
          <Sparkles className="h-4 w-4" />
          <span>Multilingual AI Intake Assistant (Marathi / Hindi / English)</span>
        </div>
        <div className="flex items-center gap-1.5 text-[11px]">
          {[
            { code: 'mr', label: 'मराठी' },
            { code: 'hi', label: 'हिन्दी' },
            { code: 'en', label: 'English' },
          ].map((l) => (
            <button
              key={l.code}
              type="button"
              onClick={() => setLanguage(l.code as 'mr' | 'hi' | 'en')}
              className={`px-2.5 py-1 rounded-lg font-semibold border ${
                language === l.code
                  ? 'bg-[#315B48] text-white border-[#315B48]'
                  : 'bg-white text-[#343A35] border-[#E5E1D7]'
              }`}
            >
              {l.label}
            </button>
          ))}
        </div>
      </div>

      <form onSubmit={handleAnalyze} className="space-y-2.5 text-xs">
        <textarea
          rows={2}
          value={inputText}
          onChange={(e) => setInputText(e.target.value)}
          placeholder={
            language === 'mr'
              ? 'तुमची मागणी किंवा निरीक्षण मराठीत लिहा किंवा बोला...'
              : language === 'hi'
              ? 'अपनी आवश्यकता या अवलोकन हिन्दी में लिखें या बोलें...'
              : 'Describe a village development need or ground observation in Marathi, Hindi, or English...'
          }
          className="w-full bg-white border border-[#E5E1D7] rounded-xl px-3 py-2 text-[#343A35]"
        />
        {voiceError && <div className="text-[11px] text-[#874532]">{voiceError}</div>}
        {recordedAudioUrl && (
          <div className="flex items-center gap-2 bg-white border border-[#E5E1D7] rounded-lg p-2">
            <span className="text-[11px] font-semibold text-[#315B48]">Recorded Audio:</span>
            <audio controls src={recordedAudioUrl} className="h-7 flex-1" />
          </div>
        )}
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={handleVoiceToggle}
            className={`px-3 py-1.5 rounded-lg font-semibold border flex items-center gap-1.5 ${
              listening || recordingAudio
                ? 'bg-[#A65D48] text-white border-[#A65D48]'
                : 'bg-white text-[#343A35] border-[#E5E1D7]'
            }`}
          >
            {listening || recordingAudio ? <MicOff className="h-3.5 w-3.5" /> : <Mic className="h-3.5 w-3.5 text-[#315B48]" />}
            <span>{recordingAudio ? 'Stop Recording' : listening ? 'Listening...' : 'Voice Input'}</span>
          </button>
          <button
            type="submit"
            disabled={loading || inputText.trim().length < 3}
            className="px-4 py-1.5 bg-[#315B48] hover:bg-[#264839] text-white rounded-lg font-bold disabled:opacity-50"
          >
            {loading ? 'Structuring Draft...' : 'Prepare Structured Draft'}
          </button>
        </div>
      </form>

      {/* Citizen Confirmation Gate */}
      {result && (
        <div className="bg-white border border-[#BCD2C4] rounded-xl p-4 space-y-3 text-xs">
          <div className="flex items-center justify-between">
            <span className="font-bold text-[#264839]">
              Confirmation Gate — Review &amp; Edit Before Submitting
            </span>
            <button type="button" onClick={() => setResult(null)} className="text-[#5B635D]">
              <X className="h-4 w-4" />
            </button>
          </div>
          <p className="text-[11px] text-[#315B48]">{result.draft.responseMessage}</p>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-2 text-[11px]">
            <div>
              <strong>Workflow:</strong> {result.draft.workflowType.replace(/_/g, ' ')}
            </div>
            <div>
              <strong>Category:</strong> {result.classification.category} (Conf: {Math.round(result.classification.confidence * 100)}%)
            </div>
          </div>

          <div className="space-y-2">
            <input
              value={editableTitle}
              onChange={(e) => setEditableTitle(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-2.5 py-1.5 font-semibold"
              aria-label="Draft title"
            />
            <textarea
              rows={2}
              value={editableDesc}
              onChange={(e) => setEditableDesc(e.target.value)}
              className="w-full bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg px-2.5 py-1.5"
              aria-label="Draft description"
            />
          </div>

          {result.draft.missingInformation.length > 0 && (
            <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-lg p-2 text-[11px] text-[#875B1E] flex items-center gap-1.5">
              <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
              <span>Missing details: {result.draft.missingInformation.join(', ')}</span>
            </div>
          )}

          {result.duplicateAnalysis.hasPotentialDuplicates && (
            <div className="bg-[#FAF4E8] border border-[#EAD7BC] rounded-lg p-2 text-[11px] text-[#875B1E]">
              <strong>Potential Related Records:</strong> {result.duplicateAnalysis.relatedReferences.join(', ')} —{' '}
              {result.duplicateAnalysis.similarityExplanation}
            </div>
          )}

          <div className="flex flex-wrap gap-2 pt-1">
            <button
              type="button"
              onClick={handleConfirm}
              className="px-4 py-1.5 bg-[#315B48] text-white rounded-lg font-bold flex items-center gap-1.5"
            >
              <CheckCircle2 className="h-3.5 w-3.5" />
              <span>Confirm &amp; Populate Form</span>
            </button>
            <button
              type="button"
              onClick={() => setResult(null)}
              className="px-3 py-1.5 bg-[#FAF8F5] border border-[#E5E1D7] rounded-lg font-semibold text-[#5B635D]"
            >
              Cancel
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
