/**
 * The M0 command surface, one class per command. In slice 01 each command is a
 * registered stub returning a "not yet implemented in M0" message; later slices
 * fill in {@code init} (05), {@code status} (11), {@code resume}/{@code clean}
 * (07/08) and the rest in M1+.
 */
package dev.forgelight.cli.commands;
