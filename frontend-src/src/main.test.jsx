import {afterEach, beforeEach, describe, expect, it, vi} from "vitest";
import {cleanup, fireEvent, render, screen, waitFor} from "@testing-library/react";
import {App} from "./main";

function jsonResponse(data, ok = true) {
    return {
        ok,
        json: async () => data
    };
}

describe("authentication flows", () => {
    beforeEach(() => {
        localStorage.clear();
        vi.stubGlobal("fetch", vi.fn());
    });

    describe("resume review interface", () => {
        beforeEach(() => {
            localStorage.clear();
            localStorage.setItem("hirelens_token", "session-token");
            vi.stubGlobal("fetch", vi.fn());
        });

        afterEach(() => {
            cleanup();
            vi.unstubAllGlobals();
        });

        it("shows a selected PDF and renders the completed review", async () => {
            fetch.mockImplementation(async (path) => {
                if (path === "/api/auth/me") return jsonResponse({id: 1, name: "Alex Doe"});
                if (path === "/api/resumes/history") return jsonResponse({content: []});
                if (path === "/api/resumes/analyze") {
                    return jsonResponse({
                        overallScore: 86,
                        summary: "A strong foundation with clear impact.",
                        roleFit: "Your experience aligns well with this role.",
                        skills: ["Java"],
                        strengths: ["Ownership"],
                        improvementSuggestions: ["Add measurable outcomes"],
                        matchedSkills: ["Java"],
                        missingSkills: []
                    });
                }
                throw new Error(`Unexpected request: ${path}`);
            });
            render(<App/>);

            expect(await screen.findByRole("heading", {name: /Welcome back/})).toBeTruthy();
            expect(document.querySelector(".brand img")?.getAttribute("src")).toBe("/hirelens-mark.svg");
            const resumeInput = screen.getByLabelText("Choose a PDF resume");
            fireEvent.change(resumeInput, {
                target: {files: [new File(["resume content"], "alex-resume.pdf", {type: "application/pdf"})]}
            });
            expect(await screen.findByText("alex-resume.pdf")).toBeTruthy();
            fireEvent.click(screen.getByRole("button", {name: /Get my resume review/}));

            expect(await screen.findByText("Your next step starts here.")).toBeTruthy();
            expect(screen.getByText("A strong foundation with clear impact.")).toBeTruthy();
            expect(screen.getByText("86")).toBeTruthy();
        });
    });

    afterEach(() => {
        cleanup();
        vi.unstubAllGlobals();
    });

    it("submits a password-reset request and displays the server response", async () => {
        fetch.mockResolvedValue(jsonResponse({message: "If an account exists, instructions will be sent."}));
        render(<App/>);

        fireEvent.click(screen.getByRole("button", {name: "Forgot password?"}));
        fireEvent.change(document.querySelector('input[name="email"]'), {
            target: {value: "person@example.com"}
        });
        fireEvent.click(screen.getByRole("button", {name: "Send reset link"}));

        expect(await screen.findByText("If an account exists, instructions will be sent.")).toBeTruthy();
        expect(fetch).toHaveBeenCalledWith("/api/auth/forgot-password", expect.objectContaining({
            method: "POST",
            body: JSON.stringify({email: "person@example.com"})
        }));
    });

    it("logs in, fetches the user and loads their analysis history", async () => {
        fetch.mockImplementation(async (path) => {
            if (path === "/api/auth/login") return jsonResponse({token: "session-token", message: "Signed in."});
            if (path === "/api/auth/me") return jsonResponse({id: 1, name: "Alex Doe", email: "alex@example.com"});
            if (path === "/api/resumes/history") return jsonResponse({content: []});
            throw new Error(`Unexpected request: ${path}`);
        });
        render(<App/>);

        fireEvent.change(document.querySelector('input[name="email"]'), {
            target: {value: "alex@example.com"}
        });
        fireEvent.change(document.querySelector('input[name="password"]'), {
            target: {value: "correct-password"}
        });
        const signInButtons = screen.getAllByRole("button", { name: "Sign in" });
        fireEvent.click(signInButtons[signInButtons.length - 1]);

        expect(await screen.findByText("Alex Doe")).toBeTruthy();
        expect(await screen.findByText("Recent reviews")).toBeTruthy();
        await waitFor(() => {
            expect(fetch).toHaveBeenCalledWith("/api/resumes/history", expect.objectContaining({
                headers: {Authorization: "Bearer session-token"}
            }));
        });
        expect(localStorage.getItem("hirelens_token")).toBe("session-token");
    });

    it("shows sign in before the resume workspace when signed out", () => {
        render(<App/>);

        expect(screen.getByRole("heading", {name: "Sign in to continue"})).toBeTruthy();
        expect(screen.getByRole("button", {name: "Sign in"})).toBeTruthy();
        expect(screen.getByText("Created by Onkar Dhumal")).toBeTruthy();
        expect(document.querySelector(".brand img")?.getAttribute("src")).toBe("/hirelens-mark.svg");
        expect(screen.queryByText("Let’s look at your resume.")).toBeNull();
        expect(screen.queryByLabelText("Choose a PDF resume")).toBeNull();
    });
});
