# BetterMe AI Coach Service

Standalone FastAPI service that handles AI Coach persona replies via Groq.

## Setup & Run (Windows PowerShell)

1. Copy `.env.example` to `.env` inside `ai-service/` and fill in `GROQ_API_KEY`, `GROQ_MODEL`, and a random shared secret for `AI_SERVICE_TOKEN`.
2. Create the virtual environment, install dependencies, and start the server:

```powershell
cd ai-service
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
uvicorn main:app --port 8000
