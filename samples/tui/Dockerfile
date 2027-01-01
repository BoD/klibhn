FROM eclipse-temurin:25
LABEL maintainer="BoD <BoD@JRAF.org>"

RUN apt-get update \
    && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
        ca-certificates ncurses-term openssh-server \
    && rm -rf /var/lib/apt/lists/* /etc/ssh/ssh_host_*_key*

COPY sshd_config /etc/ssh/sshd_config_hn
COPY start-sshd /usr/local/bin/start-hn-sshd
COPY accept-any-key start-tui /usr/local/bin/

# SSH sessions use a system PATH, so make Temurin's launcher available there.
RUN ln -s "$JAVA_HOME/bin/java" /usr/local/bin/java \
    && chmod 0755 /usr/local/bin/start-hn-sshd /usr/local/bin/accept-any-key /usr/local/bin/start-tui \
    && useradd --create-home --shell /bin/sh hn \
    && passwd -d hn

EXPOSE 2222
ENTRYPOINT ["/usr/local/bin/start-hn-sshd"]

COPY tui-jvm/ /opt/hn/tui-jvm/
