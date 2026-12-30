import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/notice_query.dart';
import '../data/notifications.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'email_code_pages.dart';
import 'formats.dart';
import 'message_view.dart';
import 'sign_in_page.dart';
import 'tab_parts.dart';
import 'theme.dart';

enum _Section { all, notices, alerts }

/// Notifications du candidat, les plus récentes d'abord. Les ouvrir remet la pastille de la cloche à zéro.
class NotificationsPage extends StatefulWidget {
  const NotificationsPage({
    super.key,
    required this.account,
    required this.onSettings,
    required this.onNotice,
    required this.onSearch,
    required this.onPremium,
    required this.onCandidacy,
  });

  final AccountController account;
  final Future<void> Function() onSettings;
  final ValueChanged<String> onNotice;
  final ValueChanged<NoticeQuery> onSearch;
  final VoidCallback onPremium;

  /// Ouvre le suivi d'une candidature.
  final Future<void> Function(TrackedApplication application) onCandidacy;

  @override
  State<NotificationsPage> createState() => _NotificationsPageState();
}

class _NotificationsPageState extends State<NotificationsPage> {
  List<CandidateNotification>? _notifications;
  ApiFailure? _failure;
  _Section _section = _Section.all;

  @override
  void initState() {
    super.initState();
    if (widget.account.signedIn) _load();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    try {
      final loaded = await widget.account.notifications();
      if (!mounted) return;
      setState(() => _notifications = loaded.all);
      if (loaded.unseen > 0) await widget.account.markNotificationsSeen();
    } on ApiException catch (error) {
      if (!mounted) return;
      // Une liste déjà affichée reste lisible hors ligne.
      if (_notifications != null && widget.account.signedIn) {
        ScaffoldMessenger.of(context)
          ..hideCurrentSnackBar()
          ..showSnackBar(
            SnackBar(
              content: Text(
                failureText(AppLocalizations.of(context), error.failure),
              ),
            ),
          );
      } else {
        setState(() {
          _notifications = null;
          _failure = error.failure;
        });
      }
    }
  }

  Future<void> _openSettings() async {
    await widget.onSettings();
    // Un réglage change aussitôt ce qui est annoncé.
    if (mounted && widget.account.signedIn) await _load();
  }

  Future<void> _verifyEmail() async {
    await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => EmailVerificationPage(account: widget.account),
      ),
    );
    if (mounted) await _load();
  }

  Future<void> _openCandidacy(TrackedApplication application) async {
    await widget.onCandidacy(application);
    // Une candidature marquée comme envoyée n'est plus rappelée.
    if (mounted && widget.account.signedIn) await _load();
  }

  /// Tout ce qui porte sur une offre ; « Mes alertes » n'en garde que ce qui vient des recherches enregistrées.
  bool _isShown(CandidateNotification notification) => switch (_section) {
    _Section.all => true,
    _Section.notices =>
      notification.notice != null ||
          notification.count > 0 ||
          notification.application != null,
    _Section.alerts => notification.search != null,
  };

  void _open(CandidateNotification notification) {
    if (notification.notice case final notice?) {
      widget.onNotice(notice.id);
      return;
    }
    if (notification.application case final application?) {
      _openCandidacy(application);
      return;
    }
    switch (notification.kind) {
      case NotificationKind.verifyEmail:
        _verifyEmail();
      case NotificationKind.premiumActive ||
          NotificationKind.premiumEnding ||
          NotificationKind.premiumEnded ||
          NotificationKind.depositRefused:
        widget.onPremium();
      default:
        widget.onSearch(
          notification.search?.query ??
              NoticeQuery(
                filters: NoticeFilters(organization: notification.organization),
              ),
        );
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(l10n.notifications),
        actions: [
          if (widget.account.signedIn)
            IconButton(
              tooltip: l10n.preferences,
              onPressed: _openSettings,
              icon: const JkIcon(JkIcons.settings, size: 29, filled: true),
            ),
        ],
        bottom: const PreferredSize(
          preferredSize: Size.fromHeight(1),
          child: Divider(),
        ),
      ),
      body: _buildBody(l10n),
    );
  }

  Widget _buildBody(AppLocalizations l10n) {
    if (!widget.account.signedIn) {
      return MessageView(
        icon: JkIcons.bell,
        text: l10n.alertsGuest,
        actionLabel: l10n.registerTitle,
        onAction: () => askToSignIn(context, widget.account),
      );
    }
    if (_failure case final failure?) {
      return FailureView(failure: failure, onRetry: _load);
    }
    final all = _notifications;
    if (all == null) return const Center(child: CircularProgressIndicator());
    final shown = [
      for (final notification in all)
        if (_isShown(notification)) notification,
    ];
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.only(top: 16, bottom: 16),
        children: [
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Row(
              spacing: 9,
              children: [
                for (final (section, label) in [
                  (_Section.all, l10n.notificationsAll),
                  (_Section.notices, l10n.notificationsNotices),
                  (_Section.alerts, l10n.notificationsAlerts),
                ])
                  TabPill(
                    label: label,
                    selected: _section == section,
                    onTap: () => setState(() => _section = section),
                  ),
              ],
            ),
          ),
          const SizedBox(height: 8),
          for (final notification in shown)
            _NotificationTile(notification, onTap: () => _open(notification)),
          if (shown.isEmpty)
            Padding(
              padding: const EdgeInsets.only(top: 60),
              child: MessageView(
                icon: JkIcons.bell,
                title: all.isEmpty ? l10n.notificationsNone : null,
                text: all.isEmpty
                    ? l10n.notificationsNoneHint
                    : l10n.notificationsNoneHere,
              ),
            ),
        ],
      ),
    );
  }
}

class _NotificationTile extends StatelessWidget {
  const _NotificationTile(this.notification, {required this.onTap});

  final CandidateNotification notification;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final (title, text) = _describe(l10n);
    return MergeSemantics(
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 13, 16, 15),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: _buildIcon(context),
              ),
              const SizedBox(width: 18),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: theme.textTheme.titleMedium),
                    const SizedBox(height: 3),
                    Text(
                      text,
                      style: theme.textTheme.bodyMedium?.copyWith(
                        height: 1.35,
                        color: context.jk.text,
                      ),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      elapsedLabel(l10n, notification.at, DateTime.now()),
                      style: theme.textTheme.bodySmall?.copyWith(fontSize: 14),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 10),
              if (notification.unseen)
                Semantics(
                  label: l10n.notificationNew,
                  child: Container(
                    key: const ValueKey('non-lue'),
                    width: 11,
                    height: 11,
                    margin: const EdgeInsets.only(top: 6),
                    decoration: BoxDecoration(
                      color: context.jk.red,
                      shape: BoxShape.circle,
                    ),
                  ),
                )
              else
                const SizedBox(width: 11),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildIcon(BuildContext context) {
    final (icon, color, filled) = switch (notification.kind) {
      NotificationKind.newNotice ||
      NotificationKind.newNotices => (JkIcons.bell, context.jk.novelty, true),
      NotificationKind.deadline => (JkIcons.clock, context.jk.reminder, false),
      NotificationKind.toSend => (
        JkIcons.clipboard,
        context.jk.reminder,
        false,
      ),
      NotificationKind.interviewSoon => (
        JkIcons.calendar,
        context.jk.reminder,
        false,
      ),
      NotificationKind.corrected || NotificationKind.documentsChanged => (
        JkIcons.info,
        context.jk.info,
        true,
      ),
      NotificationKind.premiumActive ||
      NotificationKind.premiumEnding ||
      NotificationKind.premiumEnded => (
        JkIcons.crown,
        JobKibarColors.gold,
        true,
      ),
      NotificationKind.depositRefused => (
        JkIcons.info,
        context.jk.reminder,
        true,
      ),
      NotificationKind.verifyEmail => (JkIcons.mail, context.jk.primary, false),
    };
    return JkIcon(icon, size: 36, color: color, filled: filled);
  }

  (String, String) _describe(AppLocalizations l10n) {
    final notice = notification.notice;
    final application = notification.application;
    final title = notice == null
        ? ''
        : notice.isTranslatedInto(l10n.localeName)
        ? notice.translatedTitle!.title
        : notice.title;
    final until = switch (notification.premiumUntil) {
      final date? => formatDate(l10n, date),
      null => '',
    };
    return switch (notification.kind) {
      NotificationKind.newNotice => (
        l10n.notifyNotice,
        l10n.notifyNoticeText(title, notice?.organization.label ?? ''),
      ),
      NotificationKind.newNotices => (
        l10n.notifyNotices,
        switch (notification.search) {
          final search? => l10n.notifyNoticesSearch(
            notification.count,
            search.name,
          ),
          null => l10n.notifyNoticesOrganization(
            notification.count,
            notification.organization?.label ?? '',
          ),
        },
      ),
      NotificationKind.deadline => (
        l10n.notifyDeadline,
        l10n.notifyDeadlineText(switch (notice?.deadline) {
          final deadline? => daysLeft(deadline, DateTime.now()),
          null => 0,
        }, title),
      ),
      NotificationKind.toSend => (
        l10n.notifyToSend,
        l10n.notifyToSendText(switch (application?.deadline) {
          final deadline? => daysLeft(deadline, DateTime.now()),
          null => 0,
        }, application?.title ?? ''),
      ),
      NotificationKind.interviewSoon => (
        l10n.notifyInterview,
        l10n.notifyInterviewText(
          application?.title ?? '',
          switch (application?.interviewOn) {
            final day? => formatDateTime(l10n, day, application?.interviewTime),
            null => '',
          },
        ),
      ),
      NotificationKind.corrected => (
        l10n.notifyUpdated,
        l10n.notifyCorrected(title),
      ),
      NotificationKind.documentsChanged => (
        l10n.notifyUpdated,
        l10n.notifyDocuments(title),
      ),
      NotificationKind.premiumActive => (
        l10n.notifyPremium,
        l10n.premiumUntil(until),
      ),
      NotificationKind.premiumEnding => (
        l10n.notifyPremiumEnding,
        l10n.premiumUntil(until),
      ),
      NotificationKind.premiumEnded => (
        l10n.notifyPremiumEnded,
        l10n.notifyPremiumEndedText(until),
      ),
      NotificationKind.depositRefused => (
        l10n.notifyDepositRefused,
        l10n.notifyDepositRefusedText,
      ),
      NotificationKind.verifyEmail => (
        l10n.notifyVerify,
        l10n.notifyVerifyText,
      ),
    };
  }
}
