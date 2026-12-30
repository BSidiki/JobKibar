import 'dart:io';
import 'dart:typed_data';

import 'package:jobkibar/cv/cv_pdf.dart';
import 'package:jobkibar/data/cv.dart';

ByteData _font(String name) =>
    ByteData.sublistView(File('assets/fonts/$name.ttf').readAsBytesSync());

CvFonts testFonts() => (
  sans: _font('NotoSans-Regular'),
  sansBold: _font('NotoSans-SemiBold'),
  serif: _font('NotoSerif-Regular'),
  serifBold: _font('NotoSerif-Bold'),
);

CvEntry entry({
  CvText? title,
  String organization = '',
  String place = '',
  CvDate? start,
  CvDate? end,
  bool ongoing = false,
  CvText? details,
}) => CvEntry()
  ..title = title ?? CvText()
  ..organization = organization
  ..place = place
  ..start = start
  ..end = end
  ..ongoing = ongoing
  ..details = details ?? CvText();

/// CV d'une personne imaginaire.
Cv sampleCv() =>
    Cv(
        name: 'Awa OUÉDRAOGO',
        email: 'awa.ouedraogo@exemple.test',
        phone: '+226 70 00 00 00',
      )
      ..address = 'Ouagadougou, Patte d’Oie'
      ..headline = CvText('Comptable', 'Accountant')
      ..summary = CvText(
        'Comptable avec cinq ans d’expérience en ONG, à l’aise avec la paie, la trésorerie et les rapports aux bailleurs. '
            'Je recherche un poste à responsabilité dans une organisation de développement.',
        'Accountant with five years of NGO experience, skilled in payroll, treasury and donor reporting.',
      )
      ..personal = CvText('Nationalité burkinabè\nPermis de conduire B')
      ..experiences = [
        entry(
          title: CvText('Assistante comptable', 'Accounting assistant'),
          organization: 'Entreprise Exemple',
          place: 'Bobo-Dioulasso',
          start: const CvDate(2019, 2),
          end: const CvDate(2020, 12),
          details: CvText(
            '- Saisie des factures et suivi des fournisseurs\n- Rapprochements bancaires mensuels',
            'Invoice entry and supplier follow-up\nMonthly bank reconciliations',
          ),
        ),
        entry(
          title: CvText('Comptable principale', 'Senior accountant'),
          organization: 'ONG Exemple',
          place: 'Ouagadougou',
          start: const CvDate(2021, 1),
          ongoing: true,
          details: CvText(
            'Préparation de la paie de 40 agents\n• Rapports financiers trimestriels à trois bailleurs\nEncadrement de deux assistants',
            'Prepared payroll for 40 staff\nQuarterly financial reports to three donors\nSupervised two assistants',
          ),
        ),
      ]
      ..educations = [
        entry(
          title: CvText(
            'Licence en comptabilité et gestion',
            'Bachelor in accounting and management',
          ),
          organization: 'Université Exemple',
          place: 'Ouagadougou',
          start: const CvDate(2015),
          end: const CvDate(2018),
          details: CvText('Mention bien', 'With honours'),
        ),
      ]
      ..skills = CvText(
        'Sage Comptabilité\nExcel avancé\nAnalyse budgétaire\nTravail en équipe',
        'Sage Accounting\nAdvanced Excel\nBudget analysis\nTeamwork',
      )
      ..languages = [
        CvSpoken(CvText('Français', 'French')),
        CvSpoken(CvText('Mooré', 'Mooré'), SpokenLevel.native),
        CvSpoken(CvText('Anglais', 'English'), SpokenLevel.intermediate),
      ]
      ..interests = CvText('Lecture\nBénévolat', 'Reading\nVolunteering')
      ..references = CvText(
        'M. Exemple, directeur, ONG Exemple, +226 70 00 00 01',
      );
