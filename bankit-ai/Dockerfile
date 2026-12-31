FROM python:3.12-slim
WORKDIR /app

# The libraries first, so Docker does not install them again after every code change
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app
COPY knowledge ./knowledge

# Not root, so a hole in a library can do less damage
RUN useradd --system bankit
USER bankit

EXPOSE 8000
CMD ["python", "-m", "uvicorn", "app.main:create_app", "--factory", "--host", "0.0.0.0", "--port", "8000"]
