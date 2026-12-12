<?xml version="1.0" encoding="UTF-8"?>
<!--
  Turns config/model/init-folder.json ($initFolder, a URL) into init-folder.xml, which the
  plugin reads at runtime (Archi Toolbox > Init folder on folders):

    <structure name="Init folder">
       <folder name="Context"/>
       <folder name="Business support"/>
    </structure>

  The JSON file is one structure: an object with its "folders", written as in
  folder-structures.json (a name, or { "name": ..., "folders": [...] }):
    { "folders": ["Context", "Business support", { "name": "Archive", "folders": ["2025"] }] }

  The input document is ignored. XSLT 3.0: run by Saxon-HE at build time (see pom.xml).
-->
<xsl:stylesheet version="3.0"
      xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
      xmlns:xs="http://www.w3.org/2001/XMLSchema"
      xmlns:map="http://www.w3.org/2005/xpath-functions/map"
      xmlns:array="http://www.w3.org/2005/xpath-functions/array"
      xmlns:f="urn:local"
      xmlns:err="http://www.w3.org/2005/xqt-errors"
      exclude-result-prefixes="#all">
   <xsl:output method="xml" encoding="UTF-8" indent="yes"/>

   <xsl:param name="initFolder" as="xs:string" required="yes"/>

   <!-- f:name and f:folders: the folders, checked and written as <folder name> -->
   <xsl:include href="folders-common.xsl"/>

   <xsl:template match="/">
      <xsl:variable name="config" as="item()?">
         <xsl:try select="parse-json(unparsed-text($initFolder, 'UTF-8'))">
            <xsl:catch>
               <xsl:message terminate="yes">init-folder.json: the file is not valid JSON: <xsl:value-of select="$err:description"/></xsl:message>
            </xsl:catch>
         </xsl:try>
      </xsl:variable>
      <xsl:if test="not($config instance of map(*))">
         <xsl:message terminate="yes">init-folder.json: the file must be one structure: { "folders": [ ... ] }.</xsl:message>
      </xsl:if>
      <xsl:for-each select="map:keys($config)[not(. = 'folders')]">
         <xsl:message terminate="yes">init-folder.json: unknown field "<xsl:value-of select="."/>" (the structure has "folders").</xsl:message>
      </xsl:for-each>
      <xsl:if test="not($config?folders instance of array(*)) or array:size($config?folders) = 0">
         <xsl:message terminate="yes">init-folder.json: "folders" must be a non-empty array of folder names or { "name": ..., "folders": [...] } objects.</xsl:message>
      </xsl:if>
      <structure name="Init folder">
         <xsl:sequence select="f:folders($config?folders, 'init-folder.json')"/>
      </structure>
   </xsl:template>
</xsl:stylesheet>
