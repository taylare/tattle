# Deploying Tattle

Made to be a light neighbour on a small server. The app is one 28 MB file, uses about 190 MB of
memory and writes nothing to disk except its system log. The database lives on MongoDB Atlas, and
the jar is built on your computer, so the server needs neither MongoDB nor Maven's download cache.

You need Java 21 and Apache on the server, which Roost already uses.

## 1. Create the free database

1. In MongoDB Atlas, create a free cluster in the region closest to the server.
2. Add a database user that can read and write only the `tattle` database.
3. Under network access, allow only the server's IP address.
4. Copy the connection string for the Java driver.

## 2. Check there is room

```bash
free -m                      # "available" should be at least 300
df -h /                      # 100 MB free is plenty
ss -ltnp | grep ':8082 '     # should print nothing
```

If memory is tight, add swap or stop another app first.

## 3. Build on your computer and copy one file

```bash
mvn clean package
ssh root@YOUR_SERVER 'mkdir -p /opt/tattle'
scp target/tattle-0.1.0.jar root@YOUR_SERVER:/opt/tattle/tattle.jar
scp deploy/tattle.service deploy/tattle.env.example deploy/apache-tattle.conf root@YOUR_SERVER:/opt/tattle/
```

## 4. Start it on the server

```bash
cd /opt/tattle
install -m 600 tattle.env.example /etc/tattle.env
nano /etc/tattle.env         # paste in the Atlas address
cp tattle.service /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now tattle
sleep 15 && curl -s http://127.0.0.1:8082/api/health
```

It should answer `{"status":"UP"}`. If not, `journalctl -u tattle -n 50` says why.

## 5. Put Apache in front

Add a DNS `A` record for `tattle.taylarechichi.com` pointing at the server, then:

```bash
cp /opt/tattle/apache-tattle.conf /etc/apache2/sites-available/tattle.conf
a2enmod proxy proxy_http
a2ensite tattle
apache2ctl configtest && systemctl reload apache2
certbot --apache -d tattle.taylarechichi.com
```

## Updating

```bash
mvn clean package
scp target/tattle-0.1.0.jar root@YOUR_SERVER:/opt/tattle/tattle.jar
ssh root@YOUR_SERVER 'systemctl restart tattle'
```

## Changing how long data is kept

MongoDB will not change an existing expiry index, and the app will refuse to start if they disagree.
After editing `tattle.retention`, drop the old index in Atlas and restart. The app creates the new one.
