import React, {useEffect, useState} from "react";
import {createRoot} from "react-dom/client";
import "./styles.css";

const API_HEADERS = () => {
    const token = localStorage.getItem("hirelens_token");
    return token ? {Authorization: `Bearer ${token}`} : {};
};

async function api(path, options = {}) {
    const response = await fetch(path, {
        ...options,
        headers: {...API_HEADERS(), ...(options.headers || {})}
    });
    let data = null;
    try {
        data = await response.json();
    } catch {
        data = null;
    }
    if (!response.ok) throw new Error(data?.message || "Request failed.");
    return data;
}

export function App() {
    const [token, setToken] = useState(localStorage.getItem("hirelens_token"));
    const [user, setUser] = useState(null);
    const [authChecking, setAuthChecking] = useState(Boolean(localStorage.getItem("hirelens_token")));
    const [notice, setNotice] = useState("");
    const [busy, setBusy] = useState(false);
    const [result, setResult] = useState(null);
    const [history, setHistory] = useState([]);
    const [resetToken] = useState(() => new URL(window.location.href).searchParams.get("resetToken") || "");
    const [resumeFile, setResumeFile] = useState(null);
    const [jobDescription, setJobDescription] = useState("");
    const [dragging, setDragging] = useState(false);
    const [resultFileName, setResultFileName] = useState("");

    useEffect(() => {
        const url = new URL(window.location.href);
        const oauthToken = url.searchParams.get("token");
        if (oauthToken) {
            localStorage.setItem("hirelens_token", oauthToken);
            setToken(oauthToken);
            window.history.replaceState({}, "", "/");
        }
    }, []);

    useEffect(() => {
        if (!token) {
            setUser(null);
            setAuthChecking(false);
            return;
        }
        let current = true;
        setAuthChecking(true);
        api("/api/auth/me")
            .then((currentUser) => {
                if (current) setUser(currentUser);
            })
            .catch(() => {
                if (current) {
                    localStorage.removeItem("hirelens_token");
                    setToken(null);
                }
            })
            .finally(() => {
                if (current) setAuthChecking(false);
            });
        return () => { current = false; };
    }, [token]);

    useEffect(() => {
        if (token) void loadHistory();
    }, [token]);

    async function loadHistory() {
        try {
            const page = await api("/api/resumes/history");
            setHistory(page.content || []);
        } catch (error) {
            setNotice(error.message);
        }
    }

    async function analyze(event) {
        event.preventDefault();
        setNotice("");
        setResult(null);
        if (!token) {
            return;
        }
        if (!(resumeFile instanceof File)) {
            setNotice("Choose a PDF resume to get started.");
            return;
        }
        if (resumeFile.size > 3 * 1024 * 1024) {
            setNotice("Your PDF is larger than 3 MB. Choose a smaller file.");
            return;
        }
        const form = new FormData();
        form.append("resume", resumeFile);
        form.append("jobDescription", jobDescription);
        setBusy(true);
        try {
            const data = await api("/api/resumes/analyze", {method: "POST", body: form});
            setResult(data);
            setResultFileName(resumeFile.name);
            if (token) void loadHistory();
        } catch (error) {
            setNotice(error.message);
        } finally {
            setBusy(false);
        }
    }

    function chooseResume(file) {
        setNotice("");
        if (!file) return;
        if (file.type !== "application/pdf" && !file.name.toLowerCase().endsWith(".pdf")) {
            setResumeFile(null);
            setNotice("That file doesn’t look like a PDF. Please choose a PDF resume.");
            return;
        }
        if (file.size > 3 * 1024 * 1024) {
            setResumeFile(null);
            setNotice("Your PDF is larger than 3 MB. Choose a smaller file.");
            return;
        }
        setResumeFile(file);
    }

    async function deleteHistory(id) {
        try {
            await api(`/api/resumes/history/${id}`, {method: "DELETE"});
            void loadHistory();
        } catch (error) {
            setNotice(error.message);
        }
    }

    function logout() {
        localStorage.removeItem("hirelens_token");
        setToken(null);
        setUser(null);
        setHistory([]);
        setResult(null);
    }

    if (!token) {
        return <AuthPage onLogin={setToken} initialResetToken={resetToken}/>;
    }

    if (authChecking || !user) {
        return <div className="app-loading" role="status"><span className="spinner"/><span>Opening your workspace…</span></div>;
    }

    return (
        <div className="app-shell">
            <header className="nav">
                <a className="brand" href="/" aria-label="HireLens AI home"><HireLensBrand/><span>HireLens<span className="brand-ai"> AI</span></span></a>
                <div className="nav-actions">
                    <span className="user-greeting"><span className="avatar">{user.name?.[0]?.toUpperCase()}</span><span>{user.name}</span></span>
                    <span className="nav-divider"/>
                    <button className="link" onClick={logout}>Sign out</button>
                </div>
            </header>
            <main>
                <section className="dashboard-welcome">
                    <div><p className="eyebrow">YOUR PERSONAL CAREER TOOLKIT</p>
                        <h1>Welcome back, <span>{user.name?.split(" ")[0] || "there"}.</span></h1>
                        <p>Your next opportunity is worth a little preparation. Let’s make your resume work harder.</p></div>
                    <div className="welcome-graphic" aria-hidden="true"><span className="graphic-orbit orbit-one"/><span className="graphic-orbit orbit-two"/><span className="graphic-brand"><HireLensBrand/></span><span className="graphic-tag">Your next chapter</span></div>
                </section>
                <div className="workspace">
                    <section className="card analyzer-card">
                        <div className="section-heading">
                            <div><span className="step-label">01 <span>— GET STARTED</span></span><h2>Let’s look at your resume.</h2><p className="subcopy">A little context helps us give you much better feedback.</p></div>
                            <span className="private-note"><span aria-hidden="true">▣</span> Private & secure</span>
                        </div>
                        <form onSubmit={analyze}>
                            <label className="field-label">Your resume <span>PDF · up to 3 MB</span></label>
                            <div className={`upload-zone ${dragging ? "is-dragging" : ""} ${resumeFile ? "has-file" : ""}`}
                                onDragOver={(event) => { event.preventDefault(); setDragging(true); }}
                                onDragLeave={() => setDragging(false)}
                                onDrop={(event) => { event.preventDefault(); setDragging(false); chooseResume(event.dataTransfer.files[0]); }}>
                                <input key={resumeFile ? resumeFile.name : "empty"} id="resume-upload" name="resume" type="file" accept="application/pdf,.pdf" aria-label="Choose a PDF resume"
                                    onChange={(event) => chooseResume(event.target.files[0])}/>
                                <label className="upload-label" htmlFor="resume-upload">
                                    <span className="upload-icon">{resumeFile ? <CheckIcon/> : <UploadIcon/>}</span>
                                    <span className="upload-copy"><strong>{resumeFile ? resumeFile.name : "Drop your resume here"}</strong><span>{resumeFile ? `${(resumeFile.size / (1024 * 1024)).toFixed(2)} MB · Ready to review` : <>or <em>browse files</em> from your device</>}</span></span>
                                </label>
                                {resumeFile && <button className="remove-file" type="button" aria-label="Remove selected resume" onClick={(event) => { event.preventDefault(); setResumeFile(null); }}>×</button>}
                            </div>
                            <div className="field-row"><label className="field-label" htmlFor="job-description">Job description <span>OPTIONAL</span></label><span className="field-hint">Helps us check your role fit</span></div>
                            <textarea id="job-description" name="jobDescription" maxLength="20000" value={jobDescription}
                                onChange={(event) => setJobDescription(event.target.value)}
                                placeholder="Paste the role description you’re applying for…"/>
                            <div className="textarea-meta"><span>Keep it focused on the role requirements</span><span>{jobDescription.length.toLocaleString()} / 20,000</span></div>
                            {notice && <div className="notice" role="alert"><span>!</span>{notice}</div>}
                            {busy ? <div className="analyzing-state" role="status"><span className="spinner"/><span><strong>Reading your resume…</strong><small>Finding the details that matter for your next move.</small></span><span className="loading-dots"><i/><i/><i/></span></div> :
                                <button className="primary-button" disabled={!resumeFile} type="submit">Get my resume review <span aria-hidden="true">→</span></button>}
                            <p className="form-footnote"><PrivacyIcon/> Your original PDF isn’t stored. Resume text is sent to Google Gemini to create your review.</p>
                        </form>
                    </section>
                    <aside className="side-panel">
                        <div className="side-intro"><span className="side-icon"><TargetIcon/></span><div><h2>A clearer next step.</h2><p>More than a score. A practical plan for your next application.</p></div></div>
                        <div className="benefit-list">
                            <div className="benefit"><span className="benefit-icon lilac"><ScoreIcon/></span><div><strong>See your strengths</strong><span>Understand what stands out to employers.</span></div></div>
                            <div className="benefit"><span className="benefit-icon mint"><TargetIcon/></span><div><strong>Find your role fit</strong><span>Match your skills to the job you want.</span></div></div>
                            <div className="benefit"><span className="benefit-icon peach"><InsightIcon/></span><div><strong>Know what to improve</strong><span>Get actionable tips, not vague advice.</span></div></div>
                        </div>
                        <div className="steps-card"><span className="steps-title">THREE SIMPLE STEPS</span><div><b>1</b><span>Upload your resume</span></div><div><b>2</b><span>Add a job description</span><small>Optional</small></div><div><b>3</b><span>Get your personal review</span></div></div>
                    </aside>
                </div>
                {result && <Result result={result} fileName={resultFileName} onClose={() => setResult(null)}/>}
                {token && (
                    <section className="card history">
                        <div className="history-heading"><div><span className="step-label">YOUR WORKSPACE</span><h2>Recent reviews</h2></div><span className="history-count">{history.length} {history.length === 1 ? "review" : "reviews"}</span></div>
                        {history.length === 0 ? <div className="empty-history"><span><DocumentIcon/></span><p>Your reviews will show up here.</p><small>Upload a resume to save your first review.</small></div> : history.map(item => (
                            <article className="history-item" key={item.id}>
                                <span className="history-file-icon"><DocumentIcon/></span>
                                <div className="history-file"><strong>{item.fileName}</strong><small>{new Date(item.createdAt).toLocaleString()}</small></div>
                                <span className="history-score"><strong>{item.analysis.overallScore}</strong><small>score</small></span>
                                <button className="history-open" onClick={() => { setResult(item.analysis); setResultFileName(item.fileName); }}>View review <span aria-hidden="true">→</span></button>
                                <button className="history-delete" aria-label={`Delete ${item.fileName}`} onClick={() => deleteHistory(item.id)}>Delete</button>
                            </article>
                        ))}
                    </section>
                )}
            </main>
        </div>
    );
}

function Result({result, fileName, onClose}) {
    const sections = [
        ["Skills found", result.skills],
        ["Strengths", result.strengths],
        ["Suggested improvements", result.improvementSuggestions],
        ["Matched skills", result.matchedSkills],
        ["Skills to build", result.missingSkills]
    ];
    return (
        <section className="card result" id="resume-result">
            <div className="result-head">
                <div><span className="step-label">YOUR PERSONAL REVIEW {fileName && `— ${fileName}`}</span><h2>Your next step starts here.</h2><p>{result.summary}</p></div>
                <div className="score-wrap"><div className="score" style={{"--score": `${Math.max(0, Math.min(100, result.overallScore)) * 3.6}deg`}}><span>{result.overallScore}</span></div><small>RESUME SCORE</small></div>
            </div>
            <div className="role-fit"><span className="role-fit-icon"><TargetIcon/></span><div><strong>Your role fit</strong><p>{result.roleFit}</p></div></div>
            <div className="result-grid">
                {sections.map(([title, values]) => (
                    <section key={title}>
                        <h3>{title}<span>{values?.length || 0}</span></h3>
                        {values?.length ? <ul>{values.map((value, index) => <li key={index}>{value}</li>)}</ul> :
                            <p className="no-items">No items to show.</p>}
                    </section>
                ))}
            </div>
            {onClose && <button className="result-close" onClick={onClose}>Close review</button>}
        </section>
    );
}

function UploadIcon() {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 16V4m0 0L7.5 8.5M12 4l4.5 4.5M5 15v4a1 1 0 001 1h12a1 1 0 001-1v-4"/></svg>;
}

function CheckIcon() {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 12 4 4L19 6"/></svg>;
}

function ScoreIcon() {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 19V5m0 14h16M8 15l4-4 3 2 5-6"/></svg>;
}

function TargetIcon() {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3"/><path d="m14 10 5-5"/></svg>;
}

function InsightIcon() {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 19V5m0 14h16M8 15l4-4 3 2 5-6"/><path d="M16 7h4v4"/></svg>;
}

function DocumentIcon() {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 3h7l4 4v14H7a2 2 0 01-2-2V5a2 2 0 012-2Zm7 0v5h5M9 13h6m-6 4h6"/></svg>;
}

function PrivacyIcon() {
    return <svg className="privacy-icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 10h14v10H5zM8 10V7a4 4 0 018 0v3"/><path d="M12 14v2"/></svg>;
}

function HireLensBrand() {
    return <span className="brand-mark"><img src="/hirelens-mark.svg" alt="" /></span>;
}

function AuthPage({onLogin, initialResetToken}) {
    const [mode, setMode] = useState(initialResetToken ? "reset" : "login");
    const [message, setMessage] = useState("");
    const [busy, setBusy] = useState(false);

    function changeMode(nextMode) {
        setMessage("");
        setMode(nextMode);
    }

    async function submit(event) {
        event.preventDefault();
        setMessage("");
        setBusy(true);
        const form = new FormData(event.currentTarget);
        const body = Object.fromEntries(form.entries());
        try {
            const endpoint = mode === "register" ? "/api/auth/register"
                : mode === "forgot" ? "/api/auth/forgot-password"
                    : mode === "reset" ? "/api/auth/reset-password"
                        : "/api/auth/login";
            const payload = mode === "reset"
                ? {token: initialResetToken, password: body.password}
                : body;
            const data = await api(endpoint, {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify(payload)
            });
            if (data.token) {
                localStorage.setItem("hirelens_token", data.token);
                onLogin(data.token);
            } else if (mode === "reset") {
                setMode("login");
                setMessage("Password updated. Sign in with your new password.");
            } else {
                setMessage(data.message);
            }
        } catch (error) {
            setMessage(error.message);
        } finally {
            setBusy(false);
        }
    }

    return (
        <div className="sign-in-screen">
            <header className="auth-topbar">
                <a className="brand" href="/" aria-label="HireLens AI home"><HireLensBrand/><span>HireLens<span className="brand-ai"> AI</span></span></a>
                <span className="topbar-note">A better next step starts here</span>
            </header>
            <main className="auth-layout">
                <section className="auth-story">
                    <div className="story-glow"/>
                    <p className="eyebrow">YOUR CAREER, WITH CLARITY</p>
                    <h1>Bring your next<br/>opportunity <span>closer.</span></h1>
                    <p className="story-copy">Get a thoughtful resume review, see how you match the role, and move forward knowing what to improve.</p>
                    <div className="story-preview">
                        <div className="preview-top"><span className="preview-badge">AI RESUME REVIEW</span><span className="preview-dots">•••</span></div>
                        <div className="preview-score-row"><span className="preview-score">86</span><div><strong>Strong foundation</strong><small>There’s a lot to build on.</small></div><span className="preview-trend">↗</span></div>
                        <div className="preview-lines"><i/><i/><i/></div>
                        <div className="preview-chip-row"><span>Clear strengths</span><span>Next steps</span><span>Role fit</span></div>
                    </div>
                    <div className="story-assurance"><span>✓</span> Your resume file isn’t stored. Your review stays in your account.</div>
                </section>
                <section className="auth-card-wrap">
                    <div className="card auth-card">
                        <span className="auth-step">{mode === "register" ? "LET’S GET YOU STARTED" : mode === "forgot" ? "ACCOUNT RECOVERY" : mode === "reset" ? "ALMOST THERE" : "WELCOME TO HIRELENS"}</span>
                        <h2>{mode === "register" ? "Create your account" : mode === "forgot" ? "Reset your password" : mode === "reset" ? "Choose a new password" : "Sign in to continue"}</h2>
                        <p className="auth-description">{mode === "register" ? "Your next career move deserves a strong start." : mode === "forgot" ? "We’ll email you a secure link to reset your password." : mode === "reset" ? "Choose a new password to get back into your workspace." : "Your personal resume workspace is just a sign-in away."}</p>
                        <form onSubmit={submit}>
                            {mode === "register" && <><label htmlFor="auth-name">Your name</label><input id="auth-name" name="name" autoComplete="name" placeholder="How should we address you?" required maxLength="100"/></>}
                            {(mode === "login" || mode === "register" || mode === "forgot") && <><label htmlFor="auth-email">Email address</label><input id="auth-email" name="email" type="email" autoComplete="email" placeholder="you@example.com" required/></>}
                            {(mode === "login" || mode === "register" || mode === "reset") && <><div className="auth-label-row"><label htmlFor="auth-password">Password</label>{mode === "login" && <button className="text-button" type="button" onClick={() => changeMode("forgot")}>Forgot password?</button>}</div><input id="auth-password" name="password" type="password" autoComplete={mode === "login" ? "current-password" : "new-password"} placeholder={mode === "login" ? "Enter your password" : "At least 8 characters"} minLength="8" maxLength="72" required/></>}
                            {message && <div className={`auth-message ${mode === "login" && message.startsWith("Password updated") ? "is-success" : ""}`} role="alert">{message}</div>}
                            <button className="auth-submit" disabled={busy}>{busy ? <><span className="spinner"/>Please wait…</> : <>{mode === "forgot" ? "Send reset link" : mode === "register" ? "Create my account" : mode === "reset" ? "Update password" : "Sign in"}<span aria-hidden="true">→</span></>}</button>
                        </form>
                        {mode === "login" && <div className="auth-divider"><span>or continue with</span></div>}
                        {mode === "login" && <a className="google-button" href="/oauth2/authorization/google"><GoogleIcon/> Continue with Google</a>}
                        <p className="auth-switch">{mode === "register" ? <>Already have an account? <button onClick={() => changeMode("login")}>Sign in</button></> :
                            mode === "login" ? <>New to HireLens? <button onClick={() => changeMode("register")}>Create a free account</button></> :
                                <>Remembered it? <button onClick={() => changeMode("login")}>Back to sign in</button></>}</p>
                        <p className="auth-legal">By continuing, you agree to use HireLens responsibly and only upload documents you’re authorized to share.</p>
                    </div>
                    <div className="auth-footer">
                        <div><span className="footer-mark"><HireLensBrand/></span> Practical feedback. A more confident next step.</div>
                        <small className="auth-credit">Created by Onkar Dhumal</small>
                    </div>
                </section>
            </main>
        </div>
    );
}

function GoogleIcon() {
    return <svg viewBox="0 0 24 24" aria-hidden="true"><path fill="#4285F4" d="M21.35 12.23c0-.72-.06-1.42-.18-2.09H12v3.96h5.23a4.47 4.47 0 01-1.94 2.93v2.43h3.14c1.84-1.7 2.92-4.2 2.92-7.23Z"/><path fill="#34A853" d="M12 21.75c2.63 0 4.84-.87 6.45-2.35l-3.14-2.43c-.87.58-1.98.93-3.31.93-2.54 0-4.7-1.72-5.47-4.04H3.28v2.5A9.74 9.74 0 0012 21.75Z"/><path fill="#FBBC05" d="M6.53 13.86a5.85 5.85 0 010-3.72v-2.5H3.28a9.75 9.75 0 000 8.72l3.25-2.5Z"/><path fill="#EA4335" d="M12 6.1c1.43 0 2.72.49 3.73 1.47l2.8-2.8A9.37 9.37 0 0012 2.25a9.74 9.74 0 00-8.72 5.39l3.25 2.5C7.3 7.82 9.46 6.1 12 6.1Z"/></svg>;
}

const rootElement = document.getElementById("root");
if (rootElement) createRoot(rootElement).render(<App/>);
