/**
 * Prévenir un joueur : sa boîte de notifications, ses préférences et l'envoi sur ses téléphones.
 *
 * <p>Une notification naît d'un événement d'un autre module. Une catégorie coupée n'écrit rien. Seules les invitations et les
 * appels d'un joueur absent partent sur le téléphone, par Expo.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *", "player :: *", "topic :: *", "game :: *", "matchmaking :: *", "moderation :: *"})
package com.joutio.notification;
