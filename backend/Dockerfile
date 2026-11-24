FROM python:3.12-slim
ENV PYTHONUNBUFFERED=1 PIP_NO_CACHE_DIR=1 OMP_NUM_THREADS=2 MODEL_DIR=/opt/models
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg libgomp1 ca-certificates && rm -rf /var/lib/apt/lists/*
COPY requirements.txt .
RUN pip install -r requirements.txt
COPY fetch_models.py .
RUN python fetch_models.py
COPY main.py .
RUN useradd --system --uid 10001 worker
USER 10001
EXPOSE 10000
CMD ["sh","-c","exec uvicorn main:app --host 0.0.0.0 --port ${PORT:-10000} --workers 1"]
