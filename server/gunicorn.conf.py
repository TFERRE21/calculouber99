def post_worker_init(worker):
    from server.app import DB, app
    from server.storage import start_backup_worker
    start_backup_worker(DB, app.logger)
