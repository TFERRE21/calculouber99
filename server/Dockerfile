FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt && useradd -u 10001 -m app && mkdir /data && chown app /data
COPY . ./server
USER app
EXPOSE 8000
CMD ["gunicorn","--workers","1","--threads","4","--bind","0.0.0.0:8000","--config","server/gunicorn.conf.py","server.app:app"]
