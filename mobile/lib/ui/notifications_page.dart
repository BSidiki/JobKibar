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

enum _Section { all, notices, reminders, system }

/// Notifications du candidat, les plus récentes d'abord. Les ouvrir remet la pastille de la cloche à zéro.
class NotificationsPage extends StatefulWidget {
  const NotificationsPage({
    super.key,
    required this.account,
    required this.onBack,
    required this.onSettings,
    required this.onNotice,
    required this.onSearch,
    required this.onPremium,
  });

  final AccountController account;
  final VoidCallback onBack;
  final Future<void> Function() onSettings;
  final ValueChanged<String> onNotice;
  final ValueChanged<NoticeQuery> onSearch;
  final VoidCallback onPremium;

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

  static _Section _sectionOf(NotificationKind kind) => switch (kind) {
    NotificationKind.newNotice ||
    NotificationKind.newNotices ||
    NotificationKind.corrected ||
    NotificationKind.documentsChanged => _Section.notices,
    NotificationKind.deadline ||
    NotificationKind.premiumEnding => _Section.reminders,
    NotificationKind.premiumActive ||
    NotificationKind.premiumEnded ||
    NotificationKind.verifyEmail => _Section.system,
  };

  void _open(CandidateNotification notification) {
    if (notification.notice case final notice?) {
      widget.onNotice(notice.id);
      return;
    }
    switch (notification.kind) {
      case NotificationKind.verifyEmail:
        _verifyEmail();
      case NotificationKind.premiumActive ||
          NotificationKind.premiumEnding ||
          NotificationKind.premiumEnded:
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
        leading: BackButton(onPressed: widget.onBack),
        title: Text(l10n.notifications),
        actions: [
          if (widget.account.signedIn)
            IconButton(
              tooltip: l10n.alertSettings,
              onPressed: _openSettings,
              icon: const JkIcon(
                JkIcons.settings,
                size: 29,
                filled: true,
                color: JobKibarColors.primary,
              ),
            ),
        ],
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
        if (_section == _Section.all ||
            _sectionOf(notification.kind) == _section)
          notification,
    ];
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.only(top: 10, bottom: 16),
        children: [
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            padding: const EdgeInsets.symmetric(horizontal: 15),
            child: Row(
              spacing: 9,
              children: [
                for (final (section, label) in [
                  (_Section.all, l10n.notificationsAll),
                  (_Section.notices, l10n.notificationsNotices),
                  (_Section.reminders, l10n.notificationsReminders),
                  (_Section.system, l10n.notificationsSystem),
                ])
                  TabPill(
                    label: label,
                    selected: _section == section,
                    onTap: () => setState(() => _section = section),
                  ),
              ],
            ),
          ),
          const SizedBox(height: 16),
          for (final notification in shown)
            ListCard(
              child: _NotificationTile(
                notification,
                onTap: () => _open(notification),
              ),
            ),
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
    final heading = Text(title, style: theme.textTheme.titleMedium);
    final elapsed = Text(
      elapsedLabel(l10n, notification.at, DateTime.now()),
      style: theme.textTheme.bodySmall,
    );
    // Grands caractères : l'heure passe sous le titre.
    final stacked = MediaQuery.textScalerOf(context).scale(10) > 13;
    return MergeSemantics(
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(15, 17, 13, 19),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Padding(
                padding: const EdgeInsets.only(top: 5),
                child: _buildIcon(),
              ),
              const SizedBox(width: 15),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    if (stacked) ...[
                      heading,
                      elapsed,
                    ] else
                      Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Expanded(child: heading),
                          const SizedBox(width: 8),
                          elapsed,
                        ],
                      ),
                    const SizedBox(height: 3),
                    Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Expanded(
                          child: Text(
                            text,
                            style: theme.textTheme.bodyMedium?.copyWith(
                              fontSize: 14.5,
                              height: 1.35,
                              color: JobKibarColors.text,
                            ),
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
                              margin: const EdgeInsets.only(top: 3, right: 2),
                              decoration: const BoxDecoration(
                                color: JobKibarColors.red,
                                shape: BoxShape.circle,
                              ),
                            ),
                          )
                        else
                          const SizedBox(width: 13),
                      ],
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildIcon() {
    final (icon, color, filled) = switch (notification.kind) {
      NotificationKind.newNotice => (JkIcons.bell, JobKibarColors.red, false),
      NotificationKind.newNotices => (
        JkIcons.rss,
        JobKibarColors.orange,
        false,
      ),
      NotificationKind.deadline => (
        JkIcons.clock,
        JobKibarColors.orange,
        false,
      ),
      NotificationKind.corrected || NotificationKind.documentsChanged => (
        JkIcons.star,
        JobKibarColors.gold,
        true,
      ),
      NotificationKind.premiumActive ||
      NotificationKind.premiumEnding ||
      NotificationKind.premiumEnded => (
        JkIcons.crown,
        JobKibarColors.gold,
        true,
      ),
      NotificationKind.verifyEmail => (
        JkIcons.mail,
        JobKibarColors.primary,
        false,
      ),
    };
    return JkIcon(icon, size: 33, color: color, filled: filled);
  }

  (String, String) _describe(AppLocalizations l10n) {
    final notice = notification.notice;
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
      NotificationKind.verifyEmail => (
        l10n.notifyVerify,
        l10n.notifyVerifyText,
      ),
    };
  }
}
