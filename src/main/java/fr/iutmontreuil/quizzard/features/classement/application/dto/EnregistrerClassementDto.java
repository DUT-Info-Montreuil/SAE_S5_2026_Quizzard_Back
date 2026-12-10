package fr.iutmontreuil.quizzard.features.classement.application.dto;

import java.util.List;

/** Nom et quiz reliés d'un classement à créer ou à modifier (UC10, écran E4). */
public record EnregistrerClassementDto(String nom, List<Long> idQuiz) {
}
